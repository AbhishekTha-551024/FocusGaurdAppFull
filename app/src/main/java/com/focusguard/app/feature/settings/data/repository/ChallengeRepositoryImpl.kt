package com.focusguard.app.feature.settings.data.repository

import android.util.Log
import com.focusguard.app.core.database.dao.PendingChangeDao
import com.focusguard.app.core.database.dao.SecurityEventDao
import com.focusguard.app.core.database.entity.EventType
import com.focusguard.app.core.database.entity.PendingChangeEntity
import com.focusguard.app.core.database.entity.SecurityEvent
import com.focusguard.app.core.datastore.FocusGuardPreferences
import com.focusguard.app.core.datastore.UptimeLedger
import com.focusguard.app.core.di.IoDispatcher
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.DelayDurationOverride
import com.focusguard.app.core.model.DelayStatus
import com.focusguard.app.core.model.PendingStatus
import com.focusguard.app.core.startup.CeStorageGate
import com.focusguard.app.domain.policy.DelayChallengePolicy
import com.focusguard.app.domain.repository.DelayChallengeGateway
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ChallengeRepo"
private const val RECONCILE_INTERVAL_MS = 5_000L

data class ChallengeSettings(
    val type: ChallengeType = ChallengeType.TYPING,
    val commitmentSentence: String = "",
    val timeDelayHours: Int = 24,
    val isChallengeActive: Boolean = false
)

@Singleton
class ChallengeRepositoryImpl @Inject constructor(
    private val pendingChangeDao: PendingChangeDao,
    private val eventDao: SecurityEventDao,
    private val prefs: FocusGuardPreferences,
    private val ceStorageGate: CeStorageGate,
    private val uptimeLedger: UptimeLedger,
    private val delayDurationOverride: DelayDurationOverride,
    private val applier: PendingChangeApplier,
    private val delayWorkScheduler: DelayWorkScheduler,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : DelayChallengeGateway {
    private val repoScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val delayCoordinator = DelayChangeCoordinator(
        pendingChangeDao = pendingChangeDao,
        currentUptimeMs = { uptimeLedger.currentUptimeMs() },
        checkpointUptimeMs = { uptimeLedger.checkpointUptimeMs() },
        delayHours = { prefs.timeDelayHours.first() },
        overrideDelayMs = { delayDurationOverride.overrideDelayMs() },
        wallClockNowMs = { System.currentTimeMillis() },
        scheduleWork = { delayMs, changeId, replace, appendIfRunning ->
            delayWorkScheduler.scheduleDelay(delayMs, changeId, replace, appendIfRunning)
        },
        cancelWork = { changeId -> delayWorkScheduler.cancel(changeId) },
        applyEntity = { change -> applier.apply(change) },
        onEventApplied = { change ->
            logEvent(EventType.APP_UNBLOCKED, "Pending change applied: ${change.changeType}")
        },
        onEventCancelled = { id ->
            logEvent(EventType.APP_BLOCKED, "Pending change cancelled (id=$id)")
        }
    )

    init {
        repoScope.launch {
            ceStorageGate.awaitUnlocked()
            // Preserve saved challengeType across restarts; purge historical rows before reconciling.
            pendingChangeDao.deleteApplied()
            try {
                reconcilePendingChanges(rescheduleUnmatured = true)
            } catch (e: Exception) {
                Log.e(TAG, "Error in startup pending changes reconciliation: ${e.message}")
            }
            while (isActive) {
                delay(RECONCILE_INTERVAL_MS)
                try {
                    reconcilePendingChanges(rescheduleUnmatured = false)
                } catch (e: Exception) {
                    Log.e(TAG, "Error in pending changes auto-reconciliation: ${e.message}")
                }
            }
        }

        repoScope.launch { prefs.challengeType.collect { } }
        repoScope.launch { prefs.commitmentSentence.collect { } }
        repoScope.launch { prefs.timeDelayHours.collect { } }
        repoScope.launch { prefs.isChallengeActive.collect { } }
    }

    val challengeType: Flow<ChallengeType> = prefs.challengeType
    val commitmentSentence: Flow<String> = prefs.commitmentSentence
    val timeDelayHours: Flow<Int> = prefs.timeDelayHours
    val isChallengeActive: Flow<Boolean> = prefs.isChallengeActive

    val challengeSettings: Flow<ChallengeSettings> = combine(
        prefs.challengeType,
        prefs.commitmentSentence,
        prefs.timeDelayHours,
        prefs.isChallengeActive
    ) { type, sentence, hours, active ->
        ChallengeSettings(type, sentence, hours, active)
    }

    val pendingChanges: Flow<List<PendingChangeEntity>> = pendingChangeDao.watchPendingChanges()
        .transform { list ->
            val now = System.currentTimeMillis()
            val uptimeNow = uptimeLedger.currentUptimeMs()
            val due = list.filter { entity -> delayCoordinator.isEntityDue(entity, now, uptimeNow) }
            if (due.isNotEmpty()) {
                repoScope.launch { reconcilePendingChanges() }
            }
            emit(list.filterNot { it in due })
        }

    suspend fun setChallengeType(type: ChallengeType) = prefs.setChallengeType(type)
    suspend fun setCommitmentSentence(sentence: String) = prefs.setCommitmentSentence(sentence)
    suspend fun setTimeDelayHours(hours: Int) = prefs.setTimeDelayHours(hours)
    suspend fun setChallengeActive(active: Boolean) = prefs.setChallengeActive(active)

    suspend fun createPendingChange(
        changeType: ChangeType,
        targetId: String,
        targetName: String = "",
        targetPayload: String? = null,
        scheduledApplyAt: Long? = null
    ): PendingChangeEntity = withContext(ioDispatcher) {
        val entity = PendingChangeEntity(
            changeType = changeType,
            targetId = targetId,
            targetName = targetName,
            targetPayload = targetPayload,
            requestedAt = System.currentTimeMillis(),
            scheduledApplyAt = scheduledApplyAt,
            status = PendingStatus.PENDING
        )
        val id = pendingChangeDao.insert(entity)
        entity.copy(id = id)
    }

    override suspend fun requiredDelayDurationMs(): Long = withContext(ioDispatcher) {
        val hours = prefs.timeDelayHours.first()
        DelayChallengePolicy.requiredDelayMs(
            delayHours = hours,
            overrideDelayMs = delayDurationOverride.overrideDelayMs()
        )
    }

    override suspend fun evaluateDelayStatus(
        changeType: ChangeType,
        targetId: String
    ): DelayStatus = withContext(ioDispatcher) {
        delayCoordinator.evaluateDelayStatus(changeType, targetId)
    }

    override suspend fun requestDelayChange(
        changeType: ChangeType,
        targetId: String,
        targetName: String,
        targetPayload: String?
    ): DelayStatus = withContext(ioDispatcher) {
        val status = delayCoordinator.requestDelayChange(changeType, targetId, targetName, targetPayload)
        Log.i(TAG, "Delay request active (type=$changeType)")
        status
    }

    suspend fun applyPendingChange(pendingChange: PendingChangeEntity) = withContext(ioDispatcher) {
        delayCoordinator.applyPendingChange(pendingChange)
    }

    override suspend fun cancelPendingChange(id: Long) = withContext(ioDispatcher) {
        delayCoordinator.cancelPendingChange(id)
    }

    override suspend fun reconcilePendingChanges(
        rescheduleUnmatured: Boolean,
        fromWorker: Boolean
    ) = withContext(ioDispatcher) {
        delayCoordinator.reconcilePendingChanges(rescheduleUnmatured, fromWorker)
    }

    suspend fun logEvent(type: EventType, detail: String = "") = withContext(ioDispatcher) {
        try {
            eventDao.insert(SecurityEvent(type = type, detail = detail))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to log security event: ${e.message}")
        }
    }
}
