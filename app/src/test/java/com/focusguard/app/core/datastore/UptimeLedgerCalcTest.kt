package com.focusguard.app.core.datastore

import com.focusguard.app.core.common.constants.Timings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UptimeLedgerCalcTest {

    @Test
    fun sameBootWithWallClockChangeOr1msJitter_creditsExactElapsedMsNotMaxStep() {
        val result = UptimeLedger.computeAccrual(
            storedTotalMs = 1_000_000L,
            storedAnchorRealtimeMs = 100_000L,
            storedBootIdMs = 1_700_000_000_000L,
            storedBootCount = 480L,
            realtimeMs = 101_000L,
            // Huge +10 day wall-clock manipulation on same boot must not trigger max-step credit.
            bootIdMs = 1_700_000_000_000L + 10L * 86_400_000L,
            currentBootCount = 480L,
            forcePersist = false
        )

        assertEquals(1_001_000L, result.totalMs)
        assertFalse(result.shouldPersist)
    }

    @Test
    fun legacyInstallUpgradeWith1msJitter_treatsAsSameBootWithinToleranceAndPersistsBootCount() {
        val result = UptimeLedger.computeAccrual(
            storedTotalMs = 500_000L,
            storedAnchorRealtimeMs = 50_000L,
            storedBootIdMs = 1_700_000_000_000L,
            storedBootCount = UptimeLedger.NO_BOOT_COUNT,
            realtimeMs = 51_000L,
            bootIdMs = 1_700_000_000_001L,
            currentBootCount = 480L,
            forcePersist = false
        )

        assertEquals(501_000L, result.totalMs)
        assertTrue(result.shouldPersist)
    }

    @Test
    fun realRebootIncrementsBootCount_creditsCappedStepAndPersists() {
        val result = UptimeLedger.computeAccrual(
            storedTotalMs = 500_000L,
            storedAnchorRealtimeMs = 50_000L,
            storedBootIdMs = 1_700_000_000_000L,
            storedBootCount = 480L,
            realtimeMs = 90_000L,
            bootIdMs = 1_700_001_000_000L,
            currentBootCount = 481L,
            forcePersist = false
        )

        assertEquals(500_000L + Timings.UPTIME_LEDGER_MAX_STEP_MS, result.totalMs)
        assertTrue(result.shouldPersist)
    }
}
