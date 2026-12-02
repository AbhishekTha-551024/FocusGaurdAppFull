package com.focusguard.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MindfulTimingPolicyTest {
    @Test
    fun storedBreathSecondsClampAndInputValidationRejectsOutOfRange() {
        val cases = mapOf(
            -1 to 6, 0 to 6, 5 to 6, 6 to 6, 7 to 7, 120 to 120,
            299 to 299, 300 to 300, 301 to 300, Int.MAX_VALUE to 300
        )
        cases.forEach { (input, expected) ->
            assertEquals(expected, MindfulTimingPolicy.coerceBreathSeconds(input))
            assertEquals(input == expected, MindfulTimingPolicy.isBreathSecondsValid(input))
        }
        assertEquals(6, MindfulTimingPolicy.DEFAULT_BREATH_SECONDS)
    }

    @Test
    fun storedAllowancesClampWithoutChangingValidValues() {
        val cases = mapOf(Int.MIN_VALUE to 1, 0 to 1, 1 to 1, 25 to 25, 60 to 60, 61 to 60, Int.MAX_VALUE to 60)
        cases.forEach { (input, expected) ->
            assertEquals(expected, MindfulTimingPolicy.coerceAllowanceMinutes(input))
            assertEquals(input == expected, MindfulTimingPolicy.isAllowanceMinutesValid(input))
        }
        assertEquals(5, MindfulTimingPolicy.DEFAULT_ALLOWANCE_MINUTES)
    }

    @Test
    fun countdownUsesDeadlineWithSecondBoundaryRounding() {
        val deadline = 302_000L
        assertEquals(300, MindfulTimingPolicy.remainingBreathSeconds(deadline, 2_000L))
        assertEquals(300, MindfulTimingPolicy.remainingBreathSeconds(deadline, 2_999L))
        assertEquals(299, MindfulTimingPolicy.remainingBreathSeconds(deadline, 3_000L))
        assertEquals(1, MindfulTimingPolicy.remainingBreathSeconds(deadline, 301_999L))
        assertEquals(0, MindfulTimingPolicy.remainingBreathSeconds(deadline, 302_000L))
        assertEquals(0, MindfulTimingPolicy.remainingBreathSeconds(deadline, 350_000L))
        assertEquals(1_000L, MindfulTimingPolicy.millisUntilBreathTick(deadline, 2_000L))
        assertEquals(1L, MindfulTimingPolicy.millisUntilBreathTick(deadline, 2_999L))
    }

    @Test
    fun allowanceRequiresCompletedBreathAndExplicitValidSelection() {
        val deadline = MindfulTimingPolicy.breathDeadline(2_000L, 10)
        assertFalse(MindfulTimingPolicy.canGrantSession(deadline, deadline - 1, 5))
        assertFalse(MindfulTimingPolicy.canGrantSession(deadline, deadline, null))
        assertFalse(MindfulTimingPolicy.canGrantSession(deadline, deadline, 0))
        assertFalse(MindfulTimingPolicy.canGrantSession(deadline, deadline, 61))
        assertTrue(MindfulTimingPolicy.canGrantSession(deadline, deadline, 1))
        assertTrue(MindfulTimingPolicy.canGrantSession(deadline, deadline + 1, 60))
    }

    @Test
    fun watchdogAllowsLongBreathAndRetainsDefaultTimeout() {
        assertEquals(180_000L, MindfulTimingPolicy.watchdogMillis(6))
        assertEquals(180_000L, MindfulTimingPolicy.watchdogMillis(150))
        assertEquals(330_000L, MindfulTimingPolicy.watchdogMillis(300))
        assertTrue(MindfulTimingPolicy.watchdogMillis(300) > 300_000L)
        assertFalse(MindfulTimingPolicy.isBreathSecondsValid(301))
    }
}
