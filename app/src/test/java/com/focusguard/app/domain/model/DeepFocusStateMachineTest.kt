package com.focusguard.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepFocusStateMachineTest {

    @Test
    fun `2 minute and 5 minute sessions count down accurately with zero timer drift`() {
        val t0 = DeepFocusClockSample(wallMs = 1_700_000_000_000L, elapsedRealtimeMs = 100_000L, bootCount = 12)
        val snap2m = DeepFocusStateMachine.start(durationMinutes = 2, now = t0)
        assertEquals(120_000L, snap2m.durationMs)

        val after60s = DeepFocusStateMachine.evaluate(
            snap2m,
            DeepFocusClockSample(wallMs = t0.wallMs + 60_000L, elapsedRealtimeMs = 160_000L, bootCount = 12)
        )
        assertEquals(DeepFocusPhase.ACTIVE, after60s.phase)
        assertEquals(60_000L, after60s.remainingMs)

        val after120s = DeepFocusStateMachine.evaluate(
            after60s.updatedSnapshot,
            DeepFocusClockSample(wallMs = t0.wallMs + 120_000L, elapsedRealtimeMs = 220_000L, bootCount = 12)
        )
        assertEquals(DeepFocusPhase.EXPIRED, after120s.phase)
        assertEquals(0L, after120s.remainingMs)
        assertFalse(after120s.updatedSnapshot.isActive)

        val snap5m = DeepFocusStateMachine.start(durationMinutes = 5, now = t0)
        assertEquals(300_000L, snap5m.durationMs)
        val after299s = DeepFocusStateMachine.evaluate(
            snap5m,
            DeepFocusClockSample(wallMs = t0.wallMs + 299_000L, elapsedRealtimeMs = 399_000L, bootCount = 12)
        )
        assertEquals(DeepFocusPhase.ACTIVE, after299s.phase)
        assertEquals(1_000L, after299s.remainingMs)
    }

    @Test
    fun `wall clock jump forward or backward does not bypass active session`() {
        val t0 = DeepFocusClockSample(wallMs = 1_700_000_000_000L, elapsedRealtimeMs = 50_000L, bootCount = 7)
        val started = DeepFocusStateMachine.start(durationMinutes = 5, now = t0)

        // Attacker pushes system clock forward +2 hours after only 30 real seconds
        val afterJumpFwd = DeepFocusStateMachine.evaluate(
            started,
            DeepFocusClockSample(
                wallMs = t0.wallMs + 7_200_000L,
                elapsedRealtimeMs = 80_000L,
                bootCount = 7
            )
        )
        assertEquals(DeepFocusPhase.ACTIVE, afterJumpFwd.phase)
        assertEquals(270_000L, afterJumpFwd.remainingMs)
        assertTrue(afterJumpFwd.didReanchor)

        // Attacker rolls clock backward -1 day after another 30 real seconds
        val afterJumpBack = DeepFocusStateMachine.evaluate(
            afterJumpFwd.updatedSnapshot,
            DeepFocusClockSample(
                wallMs = t0.wallMs - 86_400_000L,
                elapsedRealtimeMs = 110_000L,
                bootCount = 7
            )
        )
        assertEquals(DeepFocusPhase.ACTIVE, afterJumpBack.phase)
        assertEquals(240_000L, afterJumpBack.remainingMs)
    }

    @Test
    fun `reboot survival credits bounded step and never cancels 5m session early`() {
        val t0 = DeepFocusClockSample(wallMs = 1_700_000_000_000L, elapsedRealtimeMs = 500_000L, bootCount = 4)
        val started = DeepFocusStateMachine.start(durationMinutes = 5, now = t0)

        // Device reboots (bootCount 4 -> 5, elapsedRealtime resets to 12s) and wall clock reads +3 hours
        val postReboot = DeepFocusStateMachine.evaluate(
            started,
            DeepFocusClockSample(
                wallMs = t0.wallMs + 10_800_000L,
                elapsedRealtimeMs = 12_000L,
                bootCount = 5
            )
        )
        assertEquals(DeepFocusPhase.ACTIVE, postReboot.phase)
        assertEquals(288_000L, postReboot.remainingMs)
        assertTrue(postReboot.updatedSnapshot.isActive)
        assertTrue(postReboot.didReanchor)
    }

    @Test
    fun `allowlist pause and manual abort transition cleanly`() {
        val t0 = DeepFocusClockSample(wallMs = 1_000_000L, elapsedRealtimeMs = 10_000L, bootCount = 1)
        val started = DeepFocusStateMachine.start(durationMinutes = 2, now = t0)

        val paused = DeepFocusStateMachine.evaluate(
            started,
            DeepFocusClockSample(wallMs = 1_030_000L, elapsedRealtimeMs = 40_000L, bootCount = 1),
            inAllowlistSurface = true
        )
        assertEquals(DeepFocusPhase.PAUSED_ALLOWLIST, paused.phase)
        assertEquals(90_000L, paused.remainingMs)

        val aborted = DeepFocusStateMachine.evaluate(
            paused.updatedSnapshot,
            DeepFocusClockSample(wallMs = 1_035_000L, elapsedRealtimeMs = 45_000L, bootCount = 1),
            manuallyAborted = true
        )
        assertEquals(DeepFocusPhase.ABORTED, aborted.phase)
        assertFalse(aborted.updatedSnapshot.isActive)
    }

    @Test
    fun `duration picker decrement does not wrap 0 to 59 and includes 2 and 5 presets`() {
        assertEquals(0, DeepFocusDurationPicker.decrementMinutes(0))
        assertEquals(0, DeepFocusDurationPicker.decrementMinutes(1))
        assertEquals(4, DeepFocusDurationPicker.decrementMinutes(5))
        assertEquals(59, DeepFocusDurationPicker.incrementMinutes(59))
        assertTrue(DeepFocusDurationPicker.PRESET_MINUTES.containsAll(listOf(2, 5, 15, 25)))
    }
}
