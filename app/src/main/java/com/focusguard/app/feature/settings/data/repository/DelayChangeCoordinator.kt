package com.focusguard.app.feature.settings.data.repository

import android.util.Log
import com.focusguard.app.core.database.dao.PendingChangeDao
import com.focusguard.app.core.database.entity.PendingChangeEntity
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.DelayStatus
import com.focusguard.app.core.model.PendingStatus
import com.focusguard.app.domain.policy.DelayChallengePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val TAG = "DelayCoordinator"

/**
 * Coordinates Delay (Waiting) request queuing, deduplication, monotonic uptime maturity checks,
 * cancellation, and single-execution idempotent application.
 */
class DelayChangeCoordinator(
    private val pendingChangeDao: PendingChangeDao,
    private val currentUptimeMs: suspend () -> Long,
    private val checkpointUptimeMs: suspend () -> Long,
    private val delayHours: suspend () -> Int,
    private val overrideDelayMs: () -> Long?,
    private val wallClockNowMs: () -> Long,
    private val scheduleWork: (delayMs: Long, changeId: Long, replace: Boolean, appendIfRunning: Boolean) -> Unit,
    private val cancelWork: (changeId: Long) -> Unit,
    private val applyEntity: suspend (PendingChangeEntity) -> PendingChangeApplyOutcome,
    private val onEventApplied: suspend (PendingChangeEntity) -> Unit,
    private val onEventCancelled: suspend (Long) -> Unit
) {
    private val reconcileMutex = Mutex()

    suspend fun evaluateDelayStatus(changeType: ChangeType, targetId: String): DelayStatus {
        val existing = pendingChangeDao.findPendingByTarget(changeType, targetId)
            ?: return DelayStatus.NoRequest
        return DelayChallengePolicy.evaluate(
            record = existing.toDelayRequestRecord(),
            currentUptimeMs = currentUptimeMs()
        )
    }

    suspend fun requestDelayChange(
        changeType: ChangeType,
        targetId: String,
        targetName: String,
        targetPayload: String? = null
    ): DelayStatus = reconcileMutex.withLock {
        val uptimeMs = checkpointUptimeMs()
        val existing = pendingChangeDao.findPendingByTarget(changeType, targetId)
        if (existing != null) {
            return@withLock DelayChallengePolicy.evaluate(
                record = existing.toDelayRequestRecord(),
                currentUptimeMs = uptimeMs
            )
        }
        val requiredMs = DelayChallengePolicy.requiredDelayMs(
            delayHours = delayHours(),
            overrideDelayMs = overrideDelayMs()
        )
        val entity = PendingChangeEntity(
            changeType = changeType,
            targetId = targetId,
            targetName = targetName,
            targetPayload = targetPayload,
            requestedAt = wallClockNowMs(),
            scheduledApplyAt = null,
            status = PendingStatus.PENDING,
            requestedAtUptimeMs = uptimeMs,
            requiredDelayMs = requiredMs
        )
        val id = pendingChangeDao.insert(entity)
        scheduleWork(requiredMs, id, true, false)
        DelayChallengePolicy.evaluate(
            record = entity.copy(id = id).toDelayRequestRecord(),
            currentUptimeMs = uptimeMs
        )
    }

    suspend fun cancelPendingChange(id: Long) = reconcileMutex.withLock {
        pendingChangeDao.deleteById(id)
        cancelWork(id)
        onEventCancelled(id)
    }

    suspend fun applyPendingChange(pendingChange: PendingChangeEntity) = reconcileMutex.withLock {
        applyIdempotent(pendingChange)
    }

    suspend fun reconcilePendingChanges(
        rescheduleUnmatured: Boolean = false,
        fromWorker: Boolean = false
    ) = reconcileMutex.withLock {
        val now = wallClockNowMs()
        val uptimeMs = currentUptimeMs()
        val allPending = pendingChangeDao.getAllPending()
        for (change in allPending) {
            if (isDelayTracked(change)) {
                when (val status = DelayChallengePolicy.evaluate(change.toDelayRequestRecord(), uptimeMs)) {
                    is DelayStatus.Matured -> applyIdempotent(change)
                    is DelayStatus.Pending -> if (rescheduleUnmatured && status.remainingMs > 0L) {
                        scheduleWork(status.remainingMs, change.id, false, fromWorker)
                    }
                    DelayStatus.NoRequest -> Unit
                }
            } else if (change.scheduledApplyAt != null && change.scheduledApplyAt <= now) {
                applyIdempotent(change)
            }
        }
    }

    fun isEntityDue(entity: PendingChangeEntity, nowMs: Long, uptimeMs: Long): Boolean {
        if (isDelayTracked(entity)) {
            return DelayChallengePolicy.evaluate(entity.toDelayRequestRecord(), uptimeMs) is DelayStatus.Matured
        }
        return entity.scheduledApplyAt != null && entity.scheduledApplyAt <= nowMs
    }

    private suspend fun applyIdempotent(pendingChange: PendingChangeEntity) {
        if (pendingChangeDao.claimForApply(pendingChange.id) == 0) return
        try {
            when (applyEntity(pendingChange)) {
                PendingChangeApplyOutcome.APPLIED -> {
                    pendingChangeDao.deleteById(pendingChange.id)
                    cancelWork(pendingChange.id)
                    onEventApplied(pendingChange)
                }
                PendingChangeApplyOutcome.DISCARD -> {
                    pendingChangeDao.deleteById(pendingChange.id)
                    cancelWork(pendingChange.id)
                }
                PendingChangeApplyOutcome.RETRYABLE -> {
                    pendingChangeDao.unclaimPending(pendingChange.id)
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                pendingChangeDao.unclaimPending(pendingChange.id)
            }
            throw e
        } catch (e: Exception) {
            withContext(NonCancellable) {
                pendingChangeDao.unclaimPending(pendingChange.id)
            }
            Log.e(TAG, "Failed to apply pending change id=${pendingChange.id}: ${e.message}", e)
        }
    }

    private fun isDelayTracked(entity: PendingChangeEntity): Boolean =
        entity.requestedAtUptimeMs != null || entity.requiredDelayMs != null
}
