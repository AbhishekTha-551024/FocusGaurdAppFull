package com.focusguard.app.service.handlers

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayStoreUninstallPromptTest {

    @Test
    fun `detects Play Store uninstall confirmation dialog targeting FocusGuard`() {
        val detected = PlayStoreUninstallPromptPolicy.isFocusGuardUninstallPrompt(
            screenText = "FocusGuard Do you want to uninstall this app? Cancel Uninstall",
            clickedText = "",
            isClickEvent = false
        )
        assertTrue(detected)
    }

    @Test
    fun `detects Play Store uninstall button click when FocusGuard is on screen`() {
        val detected = PlayStoreUninstallPromptPolicy.isFocusGuardUninstallPrompt(
            screenText = "FocusGuard App Blocker & Screen Time Open Uninstall",
            clickedText = "Uninstall",
            isClickEvent = true
        )
        assertTrue(detected)
    }

    @Test
    fun `does not trigger when browsing FocusGuard Play Store listing without uninstall prompt or click`() {
        val detected = PlayStoreUninstallPromptPolicy.isFocusGuardUninstallPrompt(
            screenText = "FocusGuard App Blocker & Screen Time Open Uninstall About this app",
            clickedText = "",
            isClickEvent = false
        )
        assertFalse(detected)
    }

    @Test
    fun `does not trigger when uninstalling another app on Play Store`() {
        val detected = PlayStoreUninstallPromptPolicy.isFocusGuardUninstallPrompt(
            screenText = "Instagram Do you want to uninstall this app? Cancel Uninstall",
            clickedText = "Uninstall",
            isClickEvent = true
        )
        assertFalse(detected)
    }
}
