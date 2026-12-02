package com.focusguard.app.domain.policy

import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.DelayRequestRecord
import com.focusguard.app.core.model.DelayStatus
import com.focusguard.app.core.model.DelaySubmitResult
import com.focusguard.app.core.model.PendingStatus
import java.util.Locale

/**
 * Pure Kotlin policy for the Delay (Waiting) accountability challenge.
 * Maturity is evaluated solely on monotonic device uptime (never wall-clock time).
 */
object DelayChallengePolicy {

    const val DEFAULT_DELAY_HOURS = 24
    const val DEFAULT_DELAY_MS = DEFAULT_DELAY_HOURS * 60L * 60L * 1_000L
    private const val MILLIS_PER_MINUTE = 60_000L

    fun requiredDelayMs(delayHours: Int, overrideDelayMs: Long? = null): Long {
        if (overrideDelayMs != null && overrideDelayMs > 0L) return overrideDelayMs
        return delayHours.coerceAtLeast(1).toLong() * 60L * MILLIS_PER_MINUTE
    }

    fun evaluate(record: DelayRequestRecord?, currentUptimeMs: Long?): DelayStatus {
        if (record == null || record.status != PendingStatus.PENDING) {
            return DelayStatus.NoRequest
        }
        val rawDelay = record.requiredDelayMs
        val displayDelay = if (rawDelay != null && rawDelay > 0L) rawDelay else DEFAULT_DELAY_MS
        val requestedAt = record.requestedAtUptimeMs
        // Fail closed on missing, negative, or backward-rewound monotonic readings.
        if (currentUptimeMs == null ||
            currentUptimeMs < 0L ||
            requestedAt == null ||
            requestedAt < 0L ||
            rawDelay == null ||
            rawDelay <= 0L ||
            currentUptimeMs < requestedAt
        ) {
            return DelayStatus.Pending(
                request = record,
                remainingMs = displayDelay,
                formattedHhMm = formatRemainingHhMm(displayDelay)
            )
        }
        val elapsedMs = currentUptimeMs - requestedAt
        if (elapsedMs >= rawDelay) {
            return DelayStatus.Matured(record)
        }
        val remainingMs = rawDelay - elapsedMs
        return DelayStatus.Pending(
            request = record,
            remainingMs = remainingMs,
            formattedHhMm = formatRemainingHhMm(remainingMs)
        )
    }

    fun formatRemainingHhMm(remainingMs: Long): String {
        val clampedMs = remainingMs.coerceAtLeast(0L)
        if (clampedMs == 0L) return "00:00"
        val totalMinutes = (clampedMs + MILLIS_PER_MINUTE - 1L) / MILLIS_PER_MINUTE
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return String.format(Locale.US, "%02d:%02d", hours, minutes)
    }

    fun findMatchingPending(
        existing: List<DelayRequestRecord>,
        changeType: ChangeType,
        targetId: String
    ): DelayRequestRecord? = existing.firstOrNull {
        it.status == PendingStatus.PENDING &&
            it.changeType == changeType &&
            it.targetId == targetId
    }

    fun submitOrReuse(
        existing: List<DelayRequestRecord>,
        candidate: DelayRequestRecord
    ): DelaySubmitResult {
        val active = findMatchingPending(existing, candidate.changeType, candidate.targetId)
        return if (active != null) {
            DelaySubmitResult.Existing(active)
        } else {
            DelaySubmitResult.Created(candidate)
        }
    }

    fun cancel(existing: List<DelayRequestRecord>, id: Long): List<DelayRequestRecord> =
        existing.filterNot { it.id == id }

    fun pendingKey(changeType: ChangeType, targetId: String): String =
        "${changeType.name}:$targetId"

    private fun isActiveDelayRequest(record: DelayRequestRecord, types: Array<out ChangeType>): Boolean =
        record.status == PendingStatus.PENDING &&
            record.requestedAtUptimeMs != null &&
            record.requiredDelayMs != null &&
            (types.isEmpty() || record.changeType in types)

    fun pendingTargetIds(records: List<DelayRequestRecord>, vararg types: ChangeType): Set<String> =
        records.asSequence()
            .filter { isActiveDelayRequest(it, types) }
            .map { it.targetId }
            .toSet()

    fun pendingTargetTypes(
        records: List<DelayRequestRecord>,
        vararg types: ChangeType
    ): Map<String, ChangeType> {
        val result = linkedMapOf<String, ChangeType>()
        for (record in records) {
            if (isActiveDelayRequest(record, types)) {
                result.putIfAbsent(record.targetId, record.changeType)
            }
        }
        return result
    }

    fun resolveEffectiveChallengeType(
        configuredType: ChallengeType,
        activeChallenge: ActiveChallengeState?,
        pendingKeys: Set<String>
    ): ChallengeType {
        val active = activeChallenge ?: return configuredType
        return if (pendingKey(active.changeType, active.targetId) in pendingKeys) {
            ChallengeType.DELAY
        } else {
            configuredType
        }
    }

    fun claimMaturedForApply(
        record: DelayRequestRecord,
        currentUptimeMs: Long?,
        markApplied: (Long) -> Boolean
    ): Boolean {
        if (evaluate(record, currentUptimeMs) !is DelayStatus.Matured) return false
        return markApplied(record.id)
    }
}
