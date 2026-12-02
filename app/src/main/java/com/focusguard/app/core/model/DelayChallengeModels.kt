package com.focusguard.app.core.model

/**
 * Pure domain snapshot of a queued delayed protection change tracked on monotonic device uptime.
 */
data class DelayRequestRecord(
    val id: Long,
    val changeType: ChangeType,
    val targetId: String,
    val targetName: String = "",
    val targetPayload: String? = null,
    val requestedAtUptimeMs: Long?,
    val requiredDelayMs: Long?,
    val status: PendingStatus = PendingStatus.PENDING
)

/**
 * Evaluation outcome for a queued delay request at a given monotonic [UptimeLedger] reading.
 */
sealed interface DelayStatus {
    data object NoRequest : DelayStatus
    data class Pending(
        val request: DelayRequestRecord,
        val remainingMs: Long,
        val formattedHhMm: String
    ) : DelayStatus
    data class Matured(val request: DelayRequestRecord) : DelayStatus
}

/**
 * Result of requesting a change under the Delay challenge (deduped per changeType + targetId).
 */
sealed interface DelaySubmitResult {
    data class Created(val request: DelayRequestRecord) : DelaySubmitResult
    data class Existing(val request: DelayRequestRecord) : DelaySubmitResult
}
