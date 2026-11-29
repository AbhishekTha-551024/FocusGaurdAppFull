package com.focusguard.app.domain.policy

enum class TamperEvidenceReason {
    NONE,
    SKIPPED_BOOT_DETECTED,
    SERVICE_UNBOUND_AFTER_BOOT,
    SERVICE_BOUND_BUT_INERT
}

data class BootTamperCheckInput(
    val protectionWasWanted: Boolean,
    val lastRecordedBootCount: Int,
    val currentBootCount: Int
)

data class ServiceLivenessInput(
    val protectionWanted: Boolean,
    val isEnabledInSettings: Boolean,
    val isServiceBound: Boolean,
    val elapsedSinceBootMs: Long,
    val lastEventElapsedMs: Long,
    val nowElapsedMs: Long
)

/**
 * Pure-Kotlin policy for U6 (Safe Mode / skipped-boot tamper evidence) and H2 (bound-but-inert
 * accessibility service detection).
 *
 * Never triggers on a normal single reboot (`currentBootCount - lastRecordedBootCount == 1`) or
 * on first-ever recording (`lastRecordedBootCount < 0`).
 */
object TamperEvidencePolicy {

    const val SERVICE_BIND_GRACE_MS = 180_000L // 3 minutes after boot
    const val INERT_THRESHOLD_MS = 120_000L // 2 minutes without any accessibility event while enabled

    fun evaluateBootDelta(input: BootTamperCheckInput): TamperEvidenceReason {
        if (!input.protectionWasWanted) return TamperEvidenceReason.NONE
        if (input.lastRecordedBootCount < 0 || input.currentBootCount < 0) return TamperEvidenceReason.NONE
        val delta = input.currentBootCount - input.lastRecordedBootCount
        return if (delta >= 2) {
            TamperEvidenceReason.SKIPPED_BOOT_DETECTED
        } else {
            TamperEvidenceReason.NONE
        }
    }

    fun evaluateServiceLiveness(input: ServiceLivenessInput): TamperEvidenceReason {
        if (!input.protectionWanted) return TamperEvidenceReason.NONE
        if (!input.isServiceBound && input.elapsedSinceBootMs >= SERVICE_BIND_GRACE_MS) {
            return TamperEvidenceReason.SERVICE_UNBOUND_AFTER_BOOT
        }
        if (input.isEnabledInSettings && input.isServiceBound && input.lastEventElapsedMs > 0L) {
            val quietMs = input.nowElapsedMs - input.lastEventElapsedMs
            if (quietMs >= INERT_THRESHOLD_MS && input.elapsedSinceBootMs >= INERT_THRESHOLD_MS) {
                return TamperEvidenceReason.SERVICE_BOUND_BUT_INERT
            }
        }
        return TamperEvidenceReason.NONE
    }
}
