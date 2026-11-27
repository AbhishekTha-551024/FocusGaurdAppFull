package com.focusguard.app.service.handlers

import com.focusguard.app.domain.model.*
import com.focusguard.app.service.utils.TamperResponse
import com.focusguard.app.service.utils.TamperResponsePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TamperResponseHandlerTest {

    private val settingsApp = TriggerAppInfo("com.android.settings", "Settings")
    private val installerApp = TriggerAppInfo("com.android.packageinstaller", "Package Installer")

    @Test
    fun exemptReasonsIncludeDeviceAdminHideAppsUninstallAndA11yDetail() {
        assertTrue(TamperResponsePolicy.isExemptFromSuppression(BlockReason.DeviceAdminDeactivation(settingsApp, true)))
        assertTrue(TamperResponsePolicy.isExemptFromSuppression(BlockReason.SettingsTamper.HideAppsBlocked(settingsApp, true)))
        assertTrue(TamperResponsePolicy.isExemptFromSuppression(BlockReason.UninstallProtection.UninstallDialog(installerApp, false)))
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
}
