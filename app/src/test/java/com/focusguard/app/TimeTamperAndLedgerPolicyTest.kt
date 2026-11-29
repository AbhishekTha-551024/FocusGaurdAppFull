package com.focusguard.app

import com.focusguard.app.domain.policy.TimeSample
import com.focusguard.app.domain.policy.TimeTamperPolicy
import com.focusguard.app.domain.policy.TimeTamperVerdict
import com.focusguard.app.domain.policy.UptimeLedgerPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeTamperAndLedgerPolicyTest {

    private class FakeClock(
        var wallMs: Long = 1_700_000_000_000L,
        var elapsedMs: Long = 100_000L,
        var bootCount: Int = 5,
        var autoTime: Boolean = false,
        var autoTz: Boolean = false
    ) {
        fun sample() = TimeSample(wallMs, elapsedMs, bootCount, autoTime, autoTz)
        fun advance(wallDelta: Long, elapsedDelta: Long) {
            wallMs += wallDelta
            elapsedMs += elapsedDelta
        }
    }

    @Test
    fun `manual jump forward raises TAMPERED_MANUAL_JUMP`() {
        val clock = FakeClock(autoTime = false)
        val base = TimeTamperPolicy.evaluate(null, clock.sample(), false)
        assertFalse(base.isTampered)

        clock.advance(wallDelta = 86_400_000L, elapsedDelta = 5_000L)
        val eval = TimeTamperPolicy.evaluate(base.updatedBaseline, clock.sample(), base.isTampered)
        assertEquals(TimeTamperVerdict.TAMPERED_MANUAL_JUMP, eval.verdict)
        assertTrue(eval.isTampered)
    }

    @Test
    fun `manual jump backward raises TAMPERED_ROLLBACK`() {
        val clock = FakeClock(autoTime = false)
        val base = TimeTamperPolicy.evaluate(null, clock.sample(), false)

        clock.advance(wallDelta = -120_000L, elapsedDelta = 2_000L)
        val eval = TimeTamperPolicy.evaluate(base.updatedBaseline, clock.sample(), base.isTampered)
        assertEquals(TimeTamperVerdict.TAMPERED_ROLLBACK, eval.verdict)
        assertTrue(eval.isTampered)
    }

    @Test
    fun `automatic network time sync forward does not false-flag tampering`() {
        val clock = FakeClock(autoTime = true, autoTz = true)
        val base = TimeTamperPolicy.evaluate(null, clock.sample(), false)

        clock.advance(wallDelta = 180_000L, elapsedDelta = 1_000L)
        val eval = TimeTamperPolicy.evaluate(base.updatedBaseline, clock.sample(), base.isTampered)
        assertEquals(TimeTamperVerdict.CLEAN, eval.verdict)
        assertFalse(eval.isTampered)
    }

    @Test
    fun `timezone hop broadcast does not false-flag tampering`() {
        val clock = FakeClock(autoTime = false, autoTz = false)
        val base = TimeTamperPolicy.evaluate(null, clock.sample(), false)

        clock.advance(wallDelta = 10_000L, elapsedDelta = 10_000L)
        val eval = TimeTamperPolicy.onSystemBroadcast(
            baseline = base.updatedBaseline,
            current = clock.sample(),
            wasTampered = base.isTampered,
            isTimeZoneOnly = true
        )
        assertEquals(TimeTamperVerdict.CLEAN, eval.verdict)
        assertFalse(eval.isTampered)
    }

    @Test
    fun `manual time broadcast with auto_time off catches jump instead of wiping baseline`() {
        val clock = FakeClock(autoTime = false)
        val base = TimeTamperPolicy.evaluate(null, clock.sample(), false)

        clock.advance(wallDelta = 3_600_000L, elapsedDelta = 1_000L)
        val eval = TimeTamperPolicy.onSystemBroadcast(
            baseline = base.updatedBaseline,
            current = clock.sample(),
            wasTampered = base.isTampered,
            isTimeZoneOnly = false
        )
        assertEquals(TimeTamperVerdict.TAMPERED_MANUAL_JUMP, eval.verdict)
        assertTrue(eval.isTampered)
    }

    @Test
    fun `reboot resets baseline cleanly without false tamper`() {
        val clock = FakeClock(autoTime = false)
        val base = TimeTamperPolicy.evaluate(null, clock.sample(), false)

        clock.bootCount += 1
        clock.elapsedMs = 15_000L
        clock.wallMs += 40_000L
        val eval = TimeTamperPolicy.evaluate(base.updatedBaseline, clock.sample(), false)
        assertEquals(TimeTamperVerdict.REBOOTED, eval.verdict)
        assertFalse(eval.isTampered)
    }

    @Test
    fun `uptime ledger ignores repeated clock flips on same boot and credits zero bonus`() {
        val bootCount = 10
        var total = 0L
        var anchorRealtime = 100_000L
        var wall = 1_700_000_000_000L
        var anchorBootId = wall - anchorRealtime

        // Simulate 50 rapid wall-clock flips (+1 day, -1 day) while only 100ms passes each time
        for (i in 1..50) {
            val currentRealtime = anchorRealtime + 100L
            wall += if (i % 2 == 0) 86_400_000L else -86_400_000L
            val res = UptimeLedgerPolicy.computeAccrual(
                storedAnchorRealtimeMs = anchorRealtime,
                storedAnchorBootIdMs = anchorBootId,
                storedAnchorBootCount = bootCount,
                currentRealtimeMs = currentRealtime,
                currentWallMs = wall,
                currentBootCount = bootCount,
                maxRebootCreditMs = 60_000L,
                persistStepMs = 60_000L
            )
            total += res.accruedMs
            if (res.shouldReanchor) {
                anchorRealtime = currentRealtime
                anchorBootId = wall - currentRealtime
            }
        }
        // Only real elapsed time (50 * 100ms = 5000ms) is credited, zero bonus from clock flips!
        assertEquals(5_000L, total)
    }

    @Test
    fun `uptime ledger fallback without bootCount credits zero on wall clock shift`() {
        val res = UptimeLedgerPolicy.computeAccrual(
            storedAnchorRealtimeMs = 100_000L,
            storedAnchorBootIdMs = 1_699_999_900_000L,
            storedAnchorBootCount = -1,
            currentRealtimeMs = 101_000L,
            currentWallMs = 1_700_086_400_000L, // jumped +1 day
            currentBootCount = -1,
            maxRebootCreditMs = 60_000L,
            persistStepMs = 60_000L
        )
        assertEquals(0L, res.accruedMs)
        assertTrue(res.shouldReanchor)
    }
}
