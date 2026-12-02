package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.domain.model.*
import com.focusguard.app.service.utils.TamperResponse
import com.focusguard.app.service.utils.TamperResponsePolicy
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TamperResponseHandlerTest {

    private val settingsApp = TriggerAppInfo("com.android.settings", "Settings")
    private val installerApp = TriggerAppInfo("com.google.android.packageinstaller", "Package Installer")

    @Test
    fun exemptReasonsIncludeDeviceAdminHideAppsUninstallAndA11yDetail() {
        assertTrue(TamperResponsePolicy.isExemptFromSuppression(BlockReason.DeviceAdminDeactivation(settingsApp, true)))
        assertTrue(TamperResponsePolicy.isExemptFromSuppression(BlockReason.SettingsTamper.HideAppsBlocked(settingsApp, true)))
        assertTrue(TamperResponsePolicy.isExemptFromSuppression(BlockReason.UninstallProtection.UninstallDialog(installerApp)))
        assertTrue(
            TamperResponsePolicy.isExemptFromSuppression(
                BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.DETAIL_PAGE)
            )
        )
    }

    @Test
    fun nonExemptClonerReturnsSilencedDuringOemScanWindow() {
        val reason = BlockReason.AntiCloner(settingsApp, ClonerDetectionSource.SETTINGS_DUAL_APPS)
        assertFalse(TamperResponsePolicy.isExemptFromSuppression(reason))
        assertEquals(
            TamperResponse.SILENT,
            TamperResponsePolicy.decide(
                isOemScanWindowActive = true,
                isExemptFromSuppression = TamperResponsePolicy.isExemptFromSuppression(reason),
                isSelfA11yProtection = TamperResponsePolicy.isSelfA11yProtectionTamper(reason)
            )
        )
    }

    @Test
    fun settingsTamper_sendsBackImmediately_thenHomeAfter120ms_thenOverlayAfter150ms() = runTest {
        val events = mutableListOf<String>()
        val loggedEvents = mutableListOf<String>()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val serviceScope = TestScope(dispatcher)
        val handler = TamperResponseHandler(
            nowElapsed = { testScheduler.currentTime },
            nowUptime = { testScheduler.currentTime },
            logInfo = {},
            logWarn = {},
            logError = { _, _ -> },
            logTamperEvent = { loggedEvents += it }
        )

        val reason = BlockReason.DeviceAdminDeactivation(settingsApp, deactivateClicked = false)
        handler.handleSecurityTamper(
            reason = reason,
            toastMessage = "Protected",
            isOemScanWindowActive = { false },
            onUpdateLastBlockTimestamp = { events += "stamp@$it" },
            triggerBlockHaptic = { events += "haptic@${testScheduler.currentTime}" },
            showHudToast = { msg -> events += "toast:$msg@${testScheduler.currentTime}" },
            sendGlobalAction = { action ->
                val label = when (action) {
                    AccessibilityService.GLOBAL_ACTION_BACK -> "BACK"
                    AccessibilityService.GLOBAL_ACTION_HOME -> "HOME"
                    else -> "ACTION_$action"
                }
                events += "$label@${testScheduler.currentTime}"
                true
            },
            launchHomeIntent = { events += "HOME_INTENT@${testScheduler.currentTime}" },
            onTriggerBlockWithHomeAlreadySent = { events += "OVERLAY@${testScheduler.currentTime}" },
            scope = serviceScope
        )

        // Synchronously: BACK ran at t=0; neither HOME nor OVERLAY has fired yet
        assertTrue(events.contains("BACK@0"))
        assertFalse(events.any { it.startsWith("HOME@") || it.startsWith("OVERLAY@") })

        // Right before 120ms delay expires: still waiting
        serviceScope.advanceTimeBy(Timings.SETTINGS_TAMPER_BACK_TO_HOME_DELAY_MS - 1)
        serviceScope.runCurrent()
        assertFalse(events.any { it.startsWith("HOME@") })

        // At 120ms: HOME fires (no redundant fallback intent when HOME succeeded); overlay waits 150ms
        serviceScope.advanceTimeBy(1L)
        serviceScope.runCurrent()
        assertTrue(events.contains("HOME@120"))
        assertFalse(events.any { it.startsWith("HOME_INTENT@") })
        assertFalse(events.any { it.startsWith("OVERLAY@") })

        // At 120 + 150 = 270ms: overlay mounts cleanly once
        serviceScope.advanceTimeBy(Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS)
        serviceScope.runCurrent()
        assertTrue(events.contains("OVERLAY@270"))
        assertEquals(1, events.count { it.startsWith("OVERLAY@") })
        assertEquals(1, loggedEvents.size)
    }

    @Test
    fun settingsTamper_dispatchesFallbackHomeIntent_onlyWhenGlobalHomeRefused() = runTest {
        val events = mutableListOf<String>()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val serviceScope = TestScope(dispatcher)
        val handler = TamperResponseHandler(
            nowElapsed = { testScheduler.currentTime },
            nowUptime = { testScheduler.currentTime },
            logInfo = {},
            logWarn = {},
            logError = { _, _ -> },
            logTamperEvent = {}
        )

        val reason = BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.DETAIL_PAGE)
        handler.handleSecurityTamper(
            reason = reason,
            toastMessage = "Protected",
            isOemScanWindowActive = { false },
            onUpdateLastBlockTimestamp = {},
            triggerBlockHaptic = {},
            showHudToast = {},
            sendGlobalAction = { action ->
                when (action) {
                    AccessibilityService.GLOBAL_ACTION_BACK -> {
                        events += "BACK@${testScheduler.currentTime}"
                        true
                    }
                    AccessibilityService.GLOBAL_ACTION_HOME -> {
                        events += "HOME_DENIED@${testScheduler.currentTime}"
                        false
                    }
                    else -> false
                }
            },
            launchHomeIntent = { events += "HOME_INTENT@${testScheduler.currentTime}" },
            onTriggerBlockWithHomeAlreadySent = { events += "OVERLAY@${testScheduler.currentTime}" },
            scope = serviceScope
        )

        serviceScope.advanceTimeBy(Timings.SETTINGS_TAMPER_BACK_TO_HOME_DELAY_MS + Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS)
        serviceScope.runCurrent()
        assertEquals(listOf("BACK@0", "HOME_DENIED@120", "HOME_INTENT@120", "OVERLAY@270"), events)
    }

    @Test
    fun cancelledJobDuringDelay_preventsStaleHomeAndOverlay() = runTest {
        val events = mutableListOf<String>()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val serviceScope = TestScope(dispatcher)
        val handler = TamperResponseHandler(
            nowElapsed = { testScheduler.currentTime },
            nowUptime = { testScheduler.currentTime },
            logInfo = {},
            logWarn = {},
            logError = { _, _ -> },
            logTamperEvent = {}
        )

        val job = handler.handleSecurityTamper(
            reason = BlockReason.SettingsTamper.DateTimeSettingsBlocked(settingsApp),
            toastMessage = "Protected",
            isOemScanWindowActive = { false },
            onUpdateLastBlockTimestamp = {},
            triggerBlockHaptic = {},
            showHudToast = {},
            sendGlobalAction = { action ->
                events += if (action == AccessibilityService.GLOBAL_ACTION_BACK) "BACK" else "HOME"
                true
            },
            launchHomeIntent = { events += "HOME_INTENT" },
            onTriggerBlockWithHomeAlreadySent = { events += "OVERLAY" },
            scope = serviceScope
        )

        serviceScope.advanceTimeBy(60L)
        job?.cancel()
        serviceScope.advanceTimeBy(500L)
        serviceScope.runCurrent()
        assertEquals(listOf("BACK"), events)
    }
}
