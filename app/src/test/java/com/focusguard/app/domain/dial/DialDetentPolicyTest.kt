package com.focusguard.app.domain.dial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialDetentPolicyTest {

    @Test
    fun `shortestAngleDelta handles 355 to 5 clockwise wrap smoothly`() {
        val delta = DialDetentPolicy.shortestAngleDelta(355f, 5f)
        assertEquals(10f, delta, 0.01f)
    }

    @Test
    fun `shortestAngleDelta handles 5 to 355 counter-clockwise wrap smoothly`() {
        val delta = DialDetentPolicy.shortestAngleDelta(5f, 355f)
        assertEquals(-10f, delta, 0.01f)
    }

    @Test
    fun `applyAngleStep crosses 60-minute hour boundary cleanly`() {
        val (next, rem) = DialDetentPolicy.applyAngleStep(
            currentTotalMinutes = 59,
            angleDeltaDeg = 12f,
            remainderDeg = 0f
        )
        assertEquals(61, next)
        assertEquals(0f, rem, 0.01f)
    }

    @Test
    fun `applyAngleStep clamps cleanly at min and max bounds`() {
        val (low, _) = DialDetentPolicy.applyAngleStep(1, -24f, 0f, minMinutes = 1, maxMinutes = 120)
        val (high, _) = DialDetentPolicy.applyAngleStep(119, 36f, 0f, minMinutes = 1, maxMinutes = 120)
        assertEquals(1, low)
        assertEquals(120, high)
    }

    @Test
    fun `magnetism snaps slowly near presets and disables during fast fling`() {
        assertEquals(25, DialDetentPolicy.applyPresetMagnetism(24, 90f))
        assertEquals(25, DialDetentPolicy.applyPresetMagnetism(26, 90f))
        assertEquals(24, DialDetentPolicy.applyPresetMagnetism(24, 300f))
    }

    @Test
    fun `isMajorDetent triggers on multiples of 5 only`() {
        assertFalse(DialDetentPolicy.isMajorDetent(0))
        assertFalse(DialDetentPolicy.isMajorDetent(13))
        assertTrue(DialDetentPolicy.isMajorDetent(15))
        assertTrue(DialDetentPolicy.isMajorDetent(60))
    }
}
