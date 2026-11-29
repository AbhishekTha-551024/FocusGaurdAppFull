package com.focusguard.app

import com.focusguard.app.domain.policy.SettingsFeatureGuardMatch
import com.focusguard.app.domain.policy.SettingsFeatureGuardPolicy
import com.focusguard.app.service.handlers.SettingsDestructiveAction
import com.focusguard.app.service.handlers.SettingsTamperPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsFeatureGuardPolicyTest {

    @Test
    fun `date and time is guarded only in strict mode`() {
        assertEquals(
            SettingsFeatureGuardMatch.NONE,
            SettingsFeatureGuardPolicy.evaluate(
                className = "com.android.settings.Settings\$DateTimeSettingsActivity",
                visibleText = "Date & time",
                targetsFocusGuard = false,
                isProtectionActive = true,
                isStrictModeActive = false
            )
        )
        assertEquals(
            SettingsFeatureGuardMatch.DATE_TIME_SETTINGS,
            SettingsFeatureGuardPolicy.evaluate(
                className = "com.android.settings.Settings\$DateTimeSettingsActivity",
                visibleText = "Date & time",
                targetsFocusGuard = false,
                isProtectionActive = true,
                isStrictModeActive = true
            )
        )
    }

    @Test
    fun `special app access targeting FocusGuard is guarded when protection active`() {
        assertEquals(
            SettingsFeatureGuardMatch.SPECIAL_APP_ACCESS_FOCUSGUARD,
            SettingsFeatureGuardPolicy.evaluate(
                className = "com.android.settings.Settings\$AppDrawOverlaySettingsActivity",
                visibleText = "FocusGuard Display over other apps",
                targetsFocusGuard = true,
                isProtectionActive = true,
                isStrictModeActive = false
            )
        )
        // Must not false-positive on another app
        assertEquals(
            SettingsFeatureGuardMatch.NONE,
            SettingsFeatureGuardPolicy.evaluate(
                className = "com.android.settings.Settings\$AppDrawOverlaySettingsActivity",
                visibleText = "Messenger Display over other apps",
                targetsFocusGuard = false,
                isProtectionActive = true,
                isStrictModeActive = false
            )
        )
    }

    @Test
    fun `users and reset options are guarded when protection active`() {
        assertEquals(
            SettingsFeatureGuardMatch.USERS_OR_RESET_OR_DEFAULT_HOME,
            SettingsFeatureGuardPolicy.evaluate(
                className = "com.android.settings.Settings\$UserSettingsActivity",
                visibleText = "Add user",
                targetsFocusGuard = false,
                isProtectionActive = true,
                isStrictModeActive = false
            )
        )
    }

    @Test
    fun `hindi and arabic destructive actions classify properly in SettingsTamperPolicy`() {
        assertEquals(
            SettingsDestructiveAction.FORCE_STOP,
            SettingsTamperPolicy.classifyClickedAction(true, "फ़ोर्स स्टॉप", false)
        )
        assertEquals(
            SettingsDestructiveAction.UNINSTALL,
            SettingsTamperPolicy.classifyClickedAction(true, "إلغاء التثبيت", false)
        )
        assertEquals(
            SettingsDestructiveAction.CLEAR_DATA,
            SettingsTamperPolicy.classifyClickedAction(true, "com.android.settings:id/clear_data", false)
        )
    }

    @Test
    fun `S5 developer options guarded in strict mode and release variant never allows bypass`() {
        // Guarded in strict mode
        assertEquals(
            SettingsFeatureGuardMatch.DEVELOPER_OPTIONS_SETTINGS,
            SettingsFeatureGuardPolicy.evaluate(
                className = "com.android.settings.Settings\$DevelopmentSettingsDashboardActivity",
                visibleText = "Developer options",
                targetsFocusGuard = false,
                isProtectionActive = true,
                isStrictModeActive = true,
                isDebugBuild = false,
                debugBypassDevOptions = true // Release ignores bypass!
            )
        )
        // Debug-only kill switch works ONLY when isDebugBuild == true
        assertEquals(
            SettingsFeatureGuardMatch.NONE,
            SettingsFeatureGuardPolicy.evaluate(
                className = "com.android.settings.Settings\$DevelopmentSettingsDashboardActivity",
                visibleText = "Developer options",
                targetsFocusGuard = false,
                isProtectionActive = true,
                isStrictModeActive = true,
                isDebugBuild = true,
                debugBypassDevOptions = true
            )
        )
        // Not guarded when strict mode is OFF
        assertEquals(
            SettingsFeatureGuardMatch.NONE,
            SettingsFeatureGuardPolicy.evaluate(
                className = "com.android.settings.Settings\$DevelopmentSettingsDashboardActivity",
                visibleText = "Developer options",
                targetsFocusGuard = false,
                isProtectionActive = false,
                isStrictModeActive = false
            )
        )
    }
}
