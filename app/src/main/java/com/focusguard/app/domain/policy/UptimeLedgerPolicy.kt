package com.focusguard.app.domain.policy

/**
 * Pure-Kotlin monotonic uptime accrual policy for [com.focusguard.app.core.datastore.UptimeLedger].
 *
 * Guarantees:
 * - Same boot (via [currentBootCount] == [storedBootCount] and non-rewound [currentRealtimeMs])
 *   accrues exact `currentRealtimeMs - storedAnchorRealtimeMs`, completely ignoring wall-clock
 *   or timezone edits.
 * - Wall-clock shifts without a reboot never credit [maxRebootCreditMs] (0ms bonus on clock flips).
 * - Actual reboots credit at most `min(maxRebootCreditMs, currentRealtimeMs)`.
 */
object UptimeLedgerPolicy {

    const val NO_ANCHOR = -1L

    data class AccrualResult(
        val accruedMs: Long,
        val shouldReanchor: Boolean
    )

    fun computeAccrual(
        storedAnchorRealtimeMs: Long,
        storedAnchorBootIdMs: Long,
        storedAnchorBootCount: Int,
        currentRealtimeMs: Long,
        currentWallMs: Long,
        currentBootCount: Int,
        maxRebootCreditMs: Long,
        persistStepMs: Long
    ): AccrualResult {
        val safeRealtime = currentRealtimeMs.coerceAtLeast(0L)
        val currentBootId = currentWallMs - safeRealtime

        if (storedAnchorRealtimeMs == NO_ANCHOR) {
            return AccrualResult(accruedMs = safeRealtime, shouldReanchor = true)
        }

        val hasBootCounts = storedAnchorBootCount >= 0 && currentBootCount >= 0
        if (hasBootCounts) {
            return if (storedAnchorBootCount == currentBootCount && safeRealtime >= storedAnchorRealtimeMs) {
                val delta = safeRealtime - storedAnchorRealtimeMs
                AccrualResult(
                    accruedMs = delta,
                    shouldReanchor = delta >= persistStepMs || storedAnchorBootIdMs != currentBootId
                )
            } else {
                // Real reboot (boot count changed or monotonic clock rewound).
                AccrualResult(
                    accruedMs = maxRebootCreditMs.coerceAtMost(safeRealtime),
                    shouldReanchor = true
                )
            }
        }

        // Fallback when OS bootCount is unavailable (< 0):
        return when {
            safeRealtime < storedAnchorRealtimeMs -> {
                // Rebooted
                AccrualResult(
                    accruedMs = maxRebootCreditMs.coerceAtMost(safeRealtime),
                    shouldReanchor = true
                )
            }
            storedAnchorBootIdMs == currentBootId -> {
                // Same boot, wall clock unchanged
                val delta = safeRealtime - storedAnchorRealtimeMs
                AccrualResult(
                    accruedMs = delta,
                    shouldReanchor = delta >= persistStepMs
                )
            }
            else -> {
                // Same boot (elapsedRealtime >= storedAnchor), wall clock/timezone was edited.
                // Credit 0ms for the unverifiable clock-flip boundary and re-anchor bootId.
                AccrualResult(accruedMs = 0L, shouldReanchor = true)
            }
        }
    }
}
