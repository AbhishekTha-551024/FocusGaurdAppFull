package com.focusguard.app

import com.focusguard.app.domain.policy.MonotonicClock
import com.focusguard.app.domain.policy.PermissionReGrantGrace
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionReGrantGraceTest {

    @Test
    fun `grace uses monotonic clock and expires at its deadline`() {
        val clock = FakeMonotonicClock()
        val grace = PermissionReGrantGrace(clock)

        assertFalse(grace.isActive())
        grace.startGraceWindow(100L)
        assertTrue(grace.isActive())

        clock.nowMs = 99L
        assertTrue(grace.isActive())
        clock.nowMs = 100L
        assertFalse(grace.isActive())
    }

    @Test
    fun `grant cancels grace immediately`() {
        val grace = PermissionReGrantGrace(FakeMonotonicClock())

        grace.startGraceWindow()
        grace.cancel()

        assertFalse(grace.isActive())
    }

    private class FakeMonotonicClock : MonotonicClock {
        var nowMs: Long = 0L
        override fun elapsedRealtimeMs(): Long = nowMs
    }
}
