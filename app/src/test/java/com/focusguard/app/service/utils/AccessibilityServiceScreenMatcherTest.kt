package com.focusguard.app.service.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityServiceScreenMatcherTest {

    @Test
    fun matches_pixelStyleTreeUnderSubSettings() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("FocusGuard Screen Protection"),
            switchNodes = listOf(
                AccessibilitySwitchSnapshot(title = "Use FocusGuard Screen Protection", checked = true),
                AccessibilitySwitchSnapshot(title = "FocusGuard Screen Protection shortcut", checked = false)
            ),
            fullScreenText = "focusguard screen protection use focusguard screen protection focusguard screen protection shortcut settings"
        )
        assertTrue(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun matches_samsungOneUiStyleTree() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.samsung.android.settings",
            className = "androidx.appcompat.app.AppCompatActivity",
            headerTexts = listOf("FocusGuard Screen Protection"),
            switchNodes = listOf(AccessibilitySwitchSnapshot(title = "On", checked = true)),
            fullScreenText = "focusguard screen protection on focusguard screen protection shortcut settings"
        )
        assertTrue(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun matches_xiaomiMiuiStyleTreeWithToggleFragment() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.miui.settings",
            className = "com.android.settings.accessibility.ToggleAccessibilityServicePreferenceFragment",
            headerTexts = listOf("FocusGuard Screen Protection"),
            switchNodes = listOf(AccessibilitySwitchSnapshot(title = "Use service", checked = true)),
            fullScreenText = "focusguard screen protection use service shortcut"
        )
        assertTrue(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun matches_vivoStyleTreeWithBlankSwitchTextAndToolbarTitle() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("FocusGuard Screen Protection", "Options", "App info"),
            switchNodes = listOf(AccessibilitySwitchSnapshot(title = "FocusGuard Screen Protection", checked = true)),
            fullScreenText = "focusguard screen protection options focusguard screen protection shortcut more focusguard screen protection settings app info"
        )
        assertTrue(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun matches_textOnlyTreeAndDifferentLocaleLabel() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "android.widget.FrameLayout",
            headerTexts = listOf("फोकसगार्ड"),
            switchNodes = emptyList(),
            fullScreenText = "फोकसगार्ड इस सेवा का इस्तेमाल करें शॉर्टकट"
        )
        assertTrue(
            AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(
                snapshot = snapshot,
                serviceLabels = listOf("फोकसगार्ड", "FocusGuard")
            )
        )
    }

    @Test
    fun rejects_accessibilityListPageContainingFocusGuardRow() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.Settings\$AccessibilitySettingsActivity",
            headerTexts = listOf("Accessibility", "FocusGuard Screen Protection", "TalkBack"),
            switchNodes = listOf(
                AccessibilitySwitchSnapshot(title = "Increase contrast", checked = false),
                AccessibilitySwitchSnapshot(title = "Mono audio", checked = false)
            ),
            fullScreenText = "accessibility downloaded services talkback select to speak focusguard screen protection on alarmy off increase contrast mono audio"
        )
        assertFalse(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun rejects_otherAppsAccessibilityServicePage() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("Alarmy"),
            switchNodes = listOf(AccessibilitySwitchSnapshot(title = "Use Alarmy", checked = true)),
            fullScreenText = "alarmy use alarmy alarmy shortcut app info"
        )
        assertFalse(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun rejects_focusGuardAppInfoPageWithUnusedAppSwitch() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.applications.InstalledAppDetailsTop",
            headerTexts = listOf("App info", "FocusGuard"),
            switchNodes = listOf(AccessibilitySwitchSnapshot(title = "Pause app activity if unused", checked = false)),
            fullScreenText = "app info focusguard open uninstall force stop storage battery usage permissions pause app activity if unused"
        )
        assertFalse(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun rejects_vivoDeviceAdminListWrappedInFrameLayoutWithMultipleSwitches() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "android.widget.FrameLayout",
            headerTexts = listOf("Device admin apps"),
            switchNodes = listOf(
                AccessibilitySwitchSnapshot(title = "Alarmy", checked = false),
                AccessibilitySwitchSnapshot(title = "FocusGuard", checked = true)
            ),
            fullScreenText = "device admin apps alarmy focusguard active device admin"
        )
        assertFalse(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun rejects_vivoSingularDeviceAdminAppListEvenWithUnknownTitleOrMultipleSwitches() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "android.widget.FrameLayout",
            headerTexts = listOf("Device admin app"),
            switchNodes = listOf(
                AccessibilitySwitchSnapshot(title = "Alarmy", checked = true),
                AccessibilitySwitchSnapshot(title = "AnyDesk", checked = false),
                AccessibilitySwitchSnapshot(title = "FocusGuard", checked = true)
            ),
            fullScreenText = "device admin app alarmy anydesk focusguard link to windows"
        )
        assertFalse(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun matches_focusGuardAccessibilityDetailEvenWhenDescriptionMentionsDeviceAdmin() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("FocusGuard Screen Protection"),
            switchNodes = listOf(AccessibilitySwitchSnapshot(title = "FocusGuard Screen Protection", checked = true)),
            fullScreenText = "focusguard screen protection use service shortcut if you turn on uninstall protection, it also detects when someone opens focusguard's uninstall or device admin screens."
        )
        assertTrue(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun ignores_focusGuardAppInfoBatteryUsageSubScreenWithSwitch() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "android.view.ViewGroup",
            headerTexts = listOf("FocusGuard", "App info"),
            switchNodes = listOf(AccessibilitySwitchSnapshot(title = "Pause app activity if unused", checked = false)),
            fullScreenText = "app info focusguard storage battery usage data usage notifications permissions pause app activity if unused"
        )
        assertFalse(AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(snapshot))
    }

    @Test
    fun explicitNonDetailExit_ignoresAllowDialogAndTransientFrames_butDetectsListAndAppInfo() {
        val allowDialogClosing = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "android.app.Dialog",
            headerTexts = emptyList(),
            switchNodes = emptyList(),
            fullScreenText = "focusguard screen protection is requesting to monitor and control device allow uninstall disable"
        )
        assertFalse(AccessibilityServiceScreenMatcher.isExplicitNonDetailSettingsScreen(allowDialogClosing))

        val blankTransitionFrame = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "android.widget.FrameLayout",
            headerTexts = emptyList(),
            switchNodes = emptyList(),
            fullScreenText = ""
        )
        assertFalse(AccessibilityServiceScreenMatcher.isExplicitNonDetailSettingsScreen(blankTransitionFrame))

        val detailScreen = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("FocusGuard Screen Protection"),
            switchNodes = listOf(AccessibilitySwitchSnapshot(title = "FocusGuard Screen Protection", checked = true)),
            fullScreenText = "focusguard screen protection use focusguard screen protection shortcut"
        )
        assertFalse(AccessibilityServiceScreenMatcher.isExplicitNonDetailSettingsScreen(detailScreen))

        val listScreen = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.Settings\$AccessibilitySettingsActivity",
            headerTexts = listOf("Accessibility"),
            switchNodes = emptyList(),
            fullScreenText = "accessibility downloaded apps focusguard screen protection on"
        )
        assertTrue(AccessibilityServiceScreenMatcher.isExplicitNonDetailSettingsScreen(listScreen))

        val appInfoScreen = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.applications.InstalledAppDetailsTop",
            headerTexts = listOf("App info", "FocusGuard"),
            switchNodes = emptyList(),
            fullScreenText = "app info focusguard open uninstall force stop storage battery usage"
        )
        assertTrue(AccessibilityServiceScreenMatcher.isExplicitNonDetailSettingsScreen(appInfoScreen))
    }
}
