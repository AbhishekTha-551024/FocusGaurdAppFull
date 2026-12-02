package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.domain.model.*
import com.focusguard.app.service.utils.TamperResponse
import com.focusguard.app.service.utils.TamperResponsePolicy
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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

    private class Harness(
        val scope: TestScope,
        private val homeSucceeds: Boolean = true,
        private val oemScanActive: Boolean = false,
        private val throwOnHaptic: Boolean = false,
        private val throwOnOverlay: Boolean = false,
        private val throwOnNav: Boolean = false
    ) {
        val events = mutableListOf<String>()
        val loggedEvents = mutableListOf<String>()
        val loggedErrors = mutableListOf<String>()
        var activeSettingsJob: Job? = null
        var lastTamperElapsed: Long = -1L

        val handler = TamperResponseHandler(
            nowElapsed = { scope.testScheduler.currentTime },
            nowUptime = { scope.testScheduler.currentTime },
            logInfo = {},
            logWarn = {},
            logError = { msg, _ -> loggedErrors += msg },
            logTamperEvent = { loggedEvents += it }
        )

        fun dispatch(reason: BlockReason, includeCooldownState: Boolean = true, oemScan: Boolean = oemScanActive): Job? {
            val now = { scope.testScheduler.currentTime }
            val isSettingsPop = TamperResponsePolicy.shouldPopBeforeHome(reason, reason.sourceApp?.packageName.orEmpty())
            val launched = handler.handleSecurityTamper(
                reason = reason,
                toastMessage = "Protected",
                isOemScanWindowActive = { oemScan },
                onUpdateLastBlockTimestamp = {},
                triggerBlockHaptic = {
                    if (throwOnHaptic) throw IllegalStateException("vibrator busy")
                    events += "HAPTIC@${now()}"
                },
                showHudToast = {},
                sendGlobalAction = { action ->
                    if (throwOnNav) throw SecurityException("nav failed")
                    val lbl = when (action) {
                        AccessibilityService.GLOBAL_ACTION_BACK -> "BACK"
                        AccessibilityService.GLOBAL_ACTION_HOME -> if (homeSucceeds) "HOME" else "HOME_DENIED"
                        else -> "ACTION_$action"
                    }
                    events += "$lbl@${now()}"
                    action == AccessibilityService.GLOBAL_ACTION_BACK || homeSucceeds
                },
                launchHomeIntent = { if (throwOnNav) throw IllegalStateException("intent failed"); events += "HOME_INTENT@${now()}" },
                onTriggerBlockWithHomeAlreadySent = {
                    if (throwOnOverlay) throw RuntimeException("WindowManager BadTokenException")
                    events += "OVERLAY@${now()}"
                },
                scope = scope,
                isTamperInFlight = if (includeCooldownState) ({ activeSettingsJob?.isActive == true }) else ({ false }),
                lastTamperElapsed = if (includeCooldownState) ({ lastTamperElapsed }) else ({ -1L }),
                onMarkTamperStarted = if (includeCooldownState) ({ lastTamperElapsed = it }) else ({}),
                onCancelPendingSettings = if (includeCooldownState) ({ activeSettingsJob?.cancel(); activeSettingsJob = null }) else ({})
            )
            if (includeCooldownState && isSettingsPop && launched != null) {
                activeSettingsJob = launched
                launched.invokeOnCompletion { if (activeSettingsJob === launched) activeSettingsJob = null }
            }
            return launched
        }
    }

    private fun TestScope.newHarness(
        homeSucceeds: Boolean = true,
        oemScanActive: Boolean = false,
        throwOnHaptic: Boolean = false,
        throwOnOverlay: Boolean = false,
        throwOnNav: Boolean = false
    ) = Harness(
        scope = TestScope(StandardTestDispatcher(testScheduler)),
        homeSucceeds = homeSucceeds,
        oemScanActive = oemScanActive,
        throwOnHaptic = throwOnHaptic,
        throwOnOverlay = throwOnOverlay,
        throwOnNav = throwOnNav
    )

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
        val h = newHarness()
        h.dispatch(BlockReason.DeviceAdminDeactivation(settingsApp, deactivateClicked = false))

        assertTrue(h.events.contains("BACK@0"))
        assertFalse(h.events.any { it.startsWith("HOME@") || it.startsWith("OVERLAY@") })

        h.scope.advanceTimeBy(Timings.SETTINGS_TAMPER_BACK_TO_HOME_DELAY_MS - 1)
        h.scope.runCurrent()
        assertFalse(h.events.any { it.startsWith("HOME@") })

        h.scope.advanceTimeBy(1L)
        h.scope.runCurrent()
        assertTrue(h.events.contains("HOME@120"))
        assertFalse(h.events.any { it.startsWith("HOME_INTENT@") || it.startsWith("OVERLAY@") })

        h.scope.advanceTimeBy(Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS)
        h.scope.runCurrent()
        assertTrue(h.events.contains("OVERLAY@270"))
        assertEquals(1, h.events.count { it.startsWith("OVERLAY@") })
        assertEquals(1, h.loggedEvents.size)
    }

    @Test
    fun settingsTamper_dispatchesFallbackHomeIntent_onlyWhenGlobalHomeRefused() = runTest {
        val h = newHarness(homeSucceeds = false)
        h.dispatch(BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.DETAIL_PAGE))

        h.scope.advanceTimeBy(Timings.SETTINGS_TAMPER_BACK_TO_HOME_DELAY_MS + Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS)
        h.scope.runCurrent()
        assertEquals(
            listOf("HAPTIC@0", "BACK@0", "HOME_DENIED@120", "HOME_INTENT@120", "OVERLAY@270"),
            h.events
        )
    }

    @Test
    fun cancelledJobDuringDelay_preventsStaleHomeAndOverlay() = runTest {
        val h = newHarness()
        val job = h.dispatch(BlockReason.SettingsTamper.DateTimeSettingsBlocked(settingsApp), includeCooldownState = false)

        h.scope.advanceTimeBy(60L)
        job?.cancel()
        h.scope.advanceTimeBy(500L)
        h.scope.runCurrent()
        assertEquals(listOf("HAPTIC@0", "BACK@0"), h.events)
    }

    @Test
    fun settingsTamper_burstDuringInFlightOrCooldown600ms_skipsDuplicates_thenRetriggersAt600ms() = runTest {
        val h = newHarness()
        val reason = BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.DETAIL_PAGE)

        assertTrue(h.dispatch(reason) != null)
        assertTrue(h.events.contains("BACK@0"))

        h.scope.advanceTimeBy(50L)
        assertTrue(h.dispatch(reason) == null)

        h.scope.advanceTimeBy(350L)
        h.scope.runCurrent()
        assertTrue(h.dispatch(reason) == null)
        assertEquals(1, h.events.count { it.startsWith("BACK@") })
        assertEquals(1, h.events.count { it.startsWith("HOME@") })
        assertEquals(1, h.events.count { it.startsWith("OVERLAY@") })

        h.scope.advanceTimeBy(200L)
        assertTrue(h.dispatch(reason) != null)
        h.scope.advanceTimeBy(Timings.SETTINGS_TAMPER_BACK_TO_HOME_DELAY_MS + Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS)
        h.scope.runCurrent()

        assertEquals(2, h.events.count { it.startsWith("BACK@") })
        assertEquals(2, h.events.count { it.startsWith("HOME@") })
        assertEquals(2, h.events.count { it.startsWith("OVERLAY@") })
        assertEquals(2, h.loggedEvents.size)
        assertTrue(h.events.containsAll(listOf("BACK@600", "HOME@720", "OVERLAY@870")))
    }

    @Test
    fun settingsTamper_hapticOverlayAndNavExceptions_caughtWithoutCrashing() = runTest {
        val h = newHarness(throwOnHaptic = true, throwOnOverlay = true, throwOnNav = true)
        h.dispatch(BlockReason.DeviceAdminDeactivation(settingsApp, deactivateClicked = true))

        h.scope.advanceTimeBy(Timings.SETTINGS_TAMPER_BACK_TO_HOME_DELAY_MS + Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS)
        h.scope.runCurrent()

        assertTrue(h.events.isEmpty())
        assertEquals(5, h.loggedErrors.size)
        assertFalse(h.activeSettingsJob?.isActive == true)
    }

    @Test
    fun uninstallDialog_runsImmediateHomeAndNotBlockedByRecentSettingsCooldown() = runTest {
        val h = newHarness()
        val settingsReason = BlockReason.DeviceAdminDeactivation(settingsApp, deactivateClicked = false)
        val uninstallReason = BlockReason.UninstallProtection.UninstallDialog(
            TriggerAppInfo("com.google.android.permissioncontroller", "Permission controller")
        )

        assertTrue(h.dispatch(settingsReason) != null)
        h.scope.advanceTimeBy(50L)
        assertTrue(h.dispatch(uninstallReason) != null)
        assertTrue(h.events.containsAll(listOf("BACK@50", "HOME@50", "HOME_INTENT@50")))

        h.scope.advanceTimeBy(Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS + 150L)
        h.scope.runCurrent()
        assertFalse(h.events.contains("HOME@120"))
        assertEquals(listOf("OVERLAY@200"), h.events.filter { it.startsWith("OVERLAY@") })
    }

    @Test
    fun oemScanWindowActive_routesSelfA11y_silencesCloner_withoutCancellingExemptSettings() = runTest {
        val h = newHarness()
        val admin = BlockReason.DeviceAdminDeactivation(settingsApp, deactivateClicked = false)
        val toggle = BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.TOGGLE_CLICK)
        val cloner = BlockReason.AntiCloner(settingsApp, ClonerDetectionSource.SETTINGS_DUAL_APPS)

        assertTrue(h.dispatch(admin, oemScan = true) != null)
        h.scope.advanceTimeBy(50L)
        assertEquals(null, h.dispatch(cloner, oemScan = true))
        h.scope.advanceTimeBy(300L)
        h.scope.runCurrent()
        assertTrue(h.events.containsAll(listOf("BACK@0", "HOME@120", "OVERLAY@270")))

        assertEquals(null, h.dispatch(toggle, oemScan = true))
        h.scope.runCurrent()
        assertTrue(h.events.contains("HAPTIC@350"))
    }
}
