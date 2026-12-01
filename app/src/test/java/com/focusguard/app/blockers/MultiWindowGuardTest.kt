package com.focusguard.app.blockers

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiWindowGuardTest {

    @Test
    fun detects_vivoFreeformAndSplitScreenBounds_withoutFalsePositivesOnFullscreenNav() {
        // Vivo floating window (810x1350 on 1080x2408) -> true
        assertTrue(MultiWindowGuard.isMultiWindowBounds(810, 1350, 1080, 2408))
        // Split screen top/bottom pane (1080x1150 on 1080x2408) -> true
        assertTrue(MultiWindowGuard.isMultiWindowBounds(1080, 1150, 1080, 2408))
        // Portrait fullscreen with 3-button nav bar (1080x2182 on 1080x2408) -> false
        assertFalse(MultiWindowGuard.isMultiWindowBounds(1080, 2182, 1080, 2408))
        // Landscape fullscreen with 3-button nav bar (2292x904 on 2408x1080) -> false
        assertFalse(MultiWindowGuard.isMultiWindowBounds(2292, 904, 2408, 1080))
        // Tiny sub-windows / handles (< 200px) -> false
        assertFalse(MultiWindowGuard.isMultiWindowBounds(810, 116, 1080, 2408))
    }
}
