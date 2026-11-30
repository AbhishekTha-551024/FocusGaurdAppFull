package com.focusguard.app.domain.policy

import org.junit.Assert.*
import org.junit.Test

class TypingChallengePolicyTest {
    private class Clock(var now: Long = 1_000, var day: String = "today") : TypingChallengeClock {
        override fun elapsedMillis() = now
        override fun dayKey() = day
    }

    private val clock = Clock()
    private val policy = TypingChallengePolicy(clock)

    @Test fun `timeout follows elapsed time across a recreated policy`() {
        val started = policy.startAttemptMillis()
        clock.now += 179_999
        val recreated = TypingChallengePolicy(clock)
        assertEquals(1, recreated.secondsRemaining(started))
        assertTrue(recreated.canConfirm("target", "target", started, null))
        clock.now++
        assertEquals(0, recreated.secondsRemaining(started))
        assertFalse(recreated.canConfirm("target", "target", started, null))
    }

    @Test fun `rejects confirmations before typing during a penalty or with the wrong text`() {
        val start = policy.startAttemptMillis()
        assertFalse(policy.canConfirm("target", "target", null, null))
        assertFalse(policy.canConfirm("targ", "target", start, null))
        assertFalse(policy.canConfirm("Target", "target", start, null))
        assertFalse(policy.canConfirm("target", "target", start, start))
        clock.now += 30_000
        assertTrue(policy.canConfirm("target", "target", start, start))
        clock.now = 0
        assertFalse(policy.canConfirm("target", "target", start, null))
    }

    @Test fun `records starts for the current day without adding a limit`() {
        val counts = mutableMapOf<String, Int>()
        val ledger = object : TypingAttemptLedger {
            override fun count(dayKey: String) = counts[dayKey] ?: 0
            override fun recordStart(dayKey: String): Int =
                (count(dayKey) + 1).also { counts[dayKey] = it }
        }
        assertEquals(0, policy.attemptsToday(ledger))
        repeat(8) { assertEquals(it + 1, policy.recordAttempt(ledger)) }
        clock.day = "tomorrow"
        assertEquals(0, policy.attemptsToday(ledger))
        assertEquals(1, policy.recordAttempt(ledger))
    }

    @Test fun `filters multi-character growth and tracks the exact matching prefix`() {
        assertNull(policy.edit("", "paste"))
        assertEquals("t", policy.edit("", "t\n"))
        assertEquals("", policy.edit("t", ""))
        assertEquals("abc", policy.edit("ab", "abc"))
        assertEquals("a", policy.edit("ab", "a"))
        assertNull(policy.edit("ab", "ac"))
        assertNull(policy.edit("ab", "b"))
        assertEquals(2, policy.matchingPrefix("tazget", "target"))
        assertEquals(6, policy.matchingPrefix("target!", "target"))
    }

    @Test fun `requires literal equality including surrounding whitespace`() {
        val start = policy.startAttemptMillis()
        assertTrue(policy.canConfirm("exact", "exact", start, null))
        assertFalse(policy.canConfirm(" exact ", "exact", start, null))
    }
}
