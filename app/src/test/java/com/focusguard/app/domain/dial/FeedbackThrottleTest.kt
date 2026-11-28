package com.focusguard.app.domain.dial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackThrottleTest {

    @Test
    fun `minor ticks respect 60Hz burst ceiling`() {
        val throttle = FeedbackThrottle()
        var now = 1_000_000_000L
        var emitted = 0
        repeat(120) {
            if (throttle.shouldEmitMinor(now)) emitted++
            now += 5_000_000L // 200Hz incoming events
        }
        assertTrue("Expected <= 35 ticks across 600ms window, got $emitted", emitted <= 36)
        assertTrue(emitted >= 25)
    }

    @Test
    fun `major tick bypasses previous minor spacing after floor`() {
        val throttle = FeedbackThrottle()
        assertTrue(throttle.shouldEmitMinor(100_000_000L))
        assertFalse(throttle.shouldEmitMajor(105_000_000L))
        assertTrue(throttle.shouldEmitMajor(115_000_000L))
        assertEquals(false, throttle.shouldEmitMinor(120_000_000L))
    }
}
