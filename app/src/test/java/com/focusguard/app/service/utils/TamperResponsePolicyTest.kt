package com.focusguard.app.service.utils

import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TamperResponsePolicyTest {

    private val settingsApp = TriggerAppInfo("com.android.settings", "Settings")
    private val installerApp = TriggerAppInfo("com.google.android.packageinstaller", "Package Installer")

    @Test
    fun isSelfA11yProtectionTamper_whenToggleClick_returnsTrue() {
        val reason = BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.TOGGLE_CLICK)
        assertTrue(TamperResponsePolicy.isSelfA11yProtectionTamper(reason))
    }

    @Test
    fun isSelfA11yProtectionTamper_whenDetailOrUninstall_returnsFalse() {
        assertFalse(
            TamperResponsePolicy.isSelfA11yProtectionTamper(
                BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.DETAIL_PAGE)
            )
        )
        assertFalse(
            TamperResponsePolicy.isSelfA11yProtectionTamper(
                BlockReason.UninstallProtection.UninstallDialog(installerApp)
            )
        )
    }

    @Test
    fun isExemptFromSuppression_coversEveryCriticalClass() {
        assertTrue(
            TamperResponsePolicy.isExemptFromSuppression(
                BlockReason.DeviceAdminDeactivation(settingsApp, deactivateClicked = false)
            )
        )
        assertTrue(
            TamperResponsePolicy.isExemptFromSuppression(
                BlockReason.SettingsTamper.HideAppsBlocked(settingsApp, inSystemSettings = true)
            )
        )
        assertTrue(
            TamperResponsePolicy.isExemptFromSuppression(
                BlockReason.UninstallProtection.UninstallDialog(installerApp)
            )
        )
        assertTrue(
            TamperResponsePolicy.isExemptFromSuppression(
                BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.DETAIL_PAGE)
            )
        )
        assertFalse(
            TamperResponsePolicy.isExemptFromSuppression(
                BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.TOGGLE_CLICK)
            )
        )
    }

    @Test
    fun decide_outsideScanWindow_alwaysRunsFullResponse() {
        for (isExempt in listOf(true, false)) {
            for (isSelfA11y in listOf(true, false)) {
                assertEquals(
                    TamperResponse.FULL_RESPONSE,
                    TamperResponsePolicy.decide(false, isExempt, isSelfA11y)
                )
            }
        }
    }

    @Test
    fun decide_insideScanWindow_exemptRunsFull_selfA11yContests_othersSilent() {
        assertEquals(TamperResponse.FULL_RESPONSE, TamperResponsePolicy.decide(true, true, false))
        assertEquals(TamperResponse.FULL_RESPONSE, TamperResponsePolicy.decide(true, true, true))
        assertEquals(TamperResponse.CONTEST_WITHOUT_NAVIGATING, TamperResponsePolicy.decide(true, false, true))
        assertEquals(TamperResponse.SILENT, TamperResponsePolicy.decide(true, false, false))
    }

    @Test
    fun decide_liveReproScenario_isContestedWithoutNavigating() {
        val reason = BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.TOGGLE_CLICK)
        val response = TamperResponsePolicy.decide(
            isOemScanWindowActive = true,
            isExemptFromSuppression = TamperResponsePolicy.isExemptFromSuppression(reason),
            isSelfA11yProtection = TamperResponsePolicy.isSelfA11yProtectionTamper(reason)
        )
        assertEquals(TamperResponse.CONTEST_WITHOUT_NAVIGATING, response)
    }

    @Test
    fun isSelfA11yContestDue_pacingWorksCorrectly() {
        assertTrue(TamperResponsePolicy.isSelfA11yContestDue(0L, 5_000L))
        assertTrue(TamperResponsePolicy.isSelfA11yContestDue(5_000L, 4_000L))
        assertFalse(TamperResponsePolicy.isSelfA11yContestDue(10_000L, 10_000L + Timings.SELF_A11Y_CONTEST_DEBOUNCE_MS - 1))
        assertTrue(TamperResponsePolicy.isSelfA11yContestDue(10_000L, 10_000L + Timings.SELF_A11Y_CONTEST_DEBOUNCE_MS))
    }

    @Test
    fun shouldPopBeforeHome_matchesSettingsReasonsOnlyAndExcludesUninstallAndCloner() {
        assertTrue(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.DeviceAdminDeactivation(settingsApp, deactivateClicked = false),
                "com.android.settings"
            )
        )
        assertTrue(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.AccessibilityDisableAttempt(settingsApp, AccessibilityTamperSurface.DETAIL_PAGE),
                "  COM.ANDROID.SETTINGS "
            )
        )
        assertTrue(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.UninstallProtection.AppInfoScreen(settingsApp, AppInfoDestructiveAction.UNINSTALL),
                "com.android.settings"
            )
        )
        assertTrue(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.UninstallProtection.SettingsForceStopOrClearData(settingsApp, ForceStopOrClearAction.FORCE_STOP),
                "com.android.settings"
            )
        )
        assertTrue(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.SettingsTamper.DateTimeSettingsBlocked(settingsApp),
                "com.android.settings"
            )
        )
        assertFalse(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.AccessibilityDisableAttempt(TriggerAppInfo("android", "Android"), AccessibilityTamperSurface.DETAIL_PAGE),
                "android"
            )
        )
        assertFalse(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.AccessibilityDisableAttempt(TriggerAppInfo("com.google.android.permissioncontroller", ""), AccessibilityTamperSurface.DETAIL_PAGE),
                "com.google.android.permissioncontroller"
            )
        )
        assertFalse(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.UninstallProtection.UninstallDialog(settingsApp),
                "com.android.settings"
            )
        )
        assertFalse(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.UninstallProtection.UninstallDialog(TriggerAppInfo("com.google.android.permissioncontroller", "")),
                "com.google.android.permissioncontroller"
            )
        )
        assertFalse(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.AntiCloner(TriggerAppInfo("com.miui.securityadd", ""), ClonerDetectionSource.CLONER_PACKAGE),
                "com.miui.securityadd"
            )
        )
        assertFalse(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.UninstallProtection.UninstallDialog(installerApp),
                installerApp.packageName
            )
        )
        assertFalse(
            TamperResponsePolicy.shouldPopBeforeHome(
                BlockReason.SettingsTamper.DateTimeSettingsBlocked(settingsApp),
                ""
            )
        )
    }

    @Test
    fun evaluateTamperEntry_enforcesInFlightAnd600msCooldownBoundaries() {
        assertEquals(
            TamperCooldownDecision.PROCEED,
            TamperResponsePolicy.evaluateTamperEntry(isInFlight = false, lastTamperElapsed = -1L, nowElapsed = 0L)
        )
        assertEquals(
            TamperCooldownDecision.SKIP_COOLDOWN,
            TamperResponsePolicy.evaluateTamperEntry(isInFlight = false, lastTamperElapsed = 0L, nowElapsed = 400L)
        )
        assertEquals(
            TamperCooldownDecision.PROCEED,
            TamperResponsePolicy.evaluateTamperEntry(isInFlight = false, lastTamperElapsed = 0L, nowElapsed = 5_000L)
        )
        assertEquals(
            TamperCooldownDecision.SKIP_IN_FLIGHT,
            TamperResponsePolicy.evaluateTamperEntry(isInFlight = true, lastTamperElapsed = 0L, nowElapsed = 10_000L)
        )
        assertEquals(
            TamperCooldownDecision.SKIP_COOLDOWN,
            TamperResponsePolicy.evaluateTamperEntry(
                isInFlight = false,
                lastTamperElapsed = 10_000L,
                nowElapsed = 10_000L + Timings.SETTINGS_TAMPER_COOLDOWN_MS - 1
            )
        )
        assertEquals(
            TamperCooldownDecision.PROCEED,
            TamperResponsePolicy.evaluateTamperEntry(
                isInFlight = false,
                lastTamperElapsed = 10_000L,
                nowElapsed = 10_000L + Timings.SETTINGS_TAMPER_COOLDOWN_MS
            )
        )
        assertEquals(
            TamperCooldownDecision.PROCEED,
            TamperResponsePolicy.evaluateTamperEntry(
                isInFlight = false,
                lastTamperElapsed = 10_000L,
                nowElapsed = 9_500L
            )
        )
    }
}
