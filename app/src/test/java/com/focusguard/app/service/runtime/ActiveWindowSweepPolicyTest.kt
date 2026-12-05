package com.focusguard.app.service.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveWindowSweepPolicyTest {

    @Test
    fun `evaluates settings package when connected and no overlay showing`() {
        assertTrue(
            shouldEvaluateSettingsOnConnect(
                pkg = "com.android.settings",
                isOverlayShowing = false,
                isAccessibilityConnected = true
            )
        )
    }

    @Test
    fun `never evaluates non-settings packages or blank packages`() {
        assertFalse(shouldEvaluateSettingsOnConnect("com.android.launcher", false, true))
        assertFalse(shouldEvaluateSettingsOnConnect("com.blockall.blocker", false, true))
        assertFalse(shouldEvaluateSettingsOnConnect("", false, true))
        assertFalse(shouldEvaluateSettingsOnConnect(null, false, true))
    }

    @Test
    fun `skips evaluation when disconnected or overlay already visible`() {
        assertFalse(shouldEvaluateSettingsOnConnect("com.android.settings", isOverlayShowing = true, isAccessibilityConnected = true))
        assertFalse(shouldEvaluateSettingsOnConnect("com.android.settings", isOverlayShowing = false, isAccessibilityConnected = false))
    }

    @Test
    fun `schedules retry when initial root package is null or blank`() {
        assertTrue(shouldRetrySettingsOnConnect(null))
        assertTrue(shouldRetrySettingsOnConnect(""))
        assertTrue(shouldRetrySettingsOnConnect("   "))
        assertFalse(shouldRetrySettingsOnConnect("com.android.settings"))
        assertFalse(shouldRetrySettingsOnConnect("com.android.launcher"))
    }
}
