package com.focusguard.app

import com.focusguard.app.domain.policy.BootTamperCheckInput
import com.focusguard.app.domain.policy.ServiceLivenessInput
import com.focusguard.app.domain.policy.TamperEvidencePolicy
import com.focusguard.app.domain.policy.TamperEvidenceReason
import org.junit.Assert.assertEquals
import org.junit.Test

class TamperEvidencePolicyTest {

    @Test
    fun `normal single reboot does not trigger tamper evidence`() {
        val reason = TamperEvidencePolicy.evaluateBootDelta(
            BootTamperCheckInput(
                protectionWasWanted = true,
                lastRecordedBootCount = 10,
                currentBootCount = 11
            )
        )
        assertEquals(TamperEvidenceReason.NONE, reason)
    }

    @Test
    fun `first boot with no prior record does not false alarm`() {
        val reason = TamperEvidencePolicy.evaluateBootDelta(
            BootTamperCheckInput(
                protectionWasWanted = true,
                lastRecordedBootCount = -1,
                currentBootCount = 11
            )
        )
        assertEquals(TamperEvidenceReason.NONE, reason)
    }

    @Test
    fun `boot delta of 2 or more while protection wanted flags SKIPPED_BOOT_DETECTED`() {
        val reason = TamperEvidencePolicy.evaluateBootDelta(
            BootTamperCheckInput(
                protectionWasWanted = true,
                lastRecordedBootCount = 10,
                currentBootCount = 12
            )
        )
        assertEquals(TamperEvidenceReason.SKIPPED_BOOT_DETECTED, reason)
    }

    @Test
    fun `boot delta of 2 or more while protection off does not alarm`() {
        val reason = TamperEvidencePolicy.evaluateBootDelta(
            BootTamperCheckInput(
                protectionWasWanted = false,
                lastRecordedBootCount = 10,
                currentBootCount = 13
            )
        )
        assertEquals(TamperEvidenceReason.NONE, reason)
    }

    @Test
    fun `unbound service past grace window raises SERVICE_UNBOUND_AFTER_BOOT`() {
        val reason = TamperEvidencePolicy.evaluateServiceLiveness(
            ServiceLivenessInput(
                protectionWanted = true,
                isEnabledInSettings = false,
                isServiceBound = false,
                elapsedSinceBootMs = 200_000L,
                lastEventElapsedMs = 0L,
                nowElapsedMs = 200_000L
            )
        )
        assertEquals(TamperEvidenceReason.SERVICE_UNBOUND_AFTER_BOOT, reason)
    }

    @Test
    fun `bound service with no events for over threshold raises SERVICE_BOUND_BUT_INERT`() {
        val reason = TamperEvidencePolicy.evaluateServiceLiveness(
            ServiceLivenessInput(
                protectionWanted = true,
                isEnabledInSettings = true,
                isServiceBound = true,
                elapsedSinceBootMs = 300_000L,
                lastEventElapsedMs = 10_000L,
                nowElapsedMs = 200_000L
            )
        )
        assertEquals(TamperEvidenceReason.SERVICE_BOUND_BUT_INERT, reason)
    }
}
