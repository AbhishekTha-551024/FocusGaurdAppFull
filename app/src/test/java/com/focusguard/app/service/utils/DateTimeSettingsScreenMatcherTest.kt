package com.focusguard.app.service.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateTimeSettingsScreenMatcherTest {

    @Test
    fun blocks_aospDateTimeSettingsActivity() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.Settings\$DateTimeSettingsActivity",
            headerTexts = listOf("Date & time"),
            switchNodes = listOf(AccessibilitySwitchSnapshot("Set time automatically", checked = true)),
            fullScreenText = "date & time set time automatically date time time zone"
        )
        assertTrue(DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(snapshot))
    }

    @Test
    fun blocks_samsungOneUiStyleTree() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.samsung.android.settings",
            className = "com.samsung.android.settings.datetime.SecDateTimeSettings",
            headerTexts = listOf("Date and time"),
            switchNodes = listOf(AccessibilitySwitchSnapshot("Automatic date and time", checked = true)),
            fullScreenText = "date and time automatic date and time set date set time select time zone"
        )
        assertTrue(DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(snapshot))
    }

    @Test
    fun blocks_xiaomiMiuiStyleTree() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.miui.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("Date & time"),
            switchNodes = listOf(AccessibilitySwitchSnapshot("Set time automatically", checked = true)),
            fullScreenText = "date & time set time automatically time zone use 24-hour format"
        )
        assertTrue(DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(snapshot))
    }

    @Test
    fun blocks_textOnlyHindiAndGenericFrameLayout() {
        val snapshot = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "android.widget.FrameLayout",
            headerTexts = emptyList(),
            switchNodes = listOf(AccessibilitySwitchSnapshot("स्वचालित दिनांक और समय", checked = true)),
            fullScreenText = "दिनांक और समय स्वचालित दिनांक और समय दिनांक सेट करें समय सेट करें समय क्षेत्र"
        )
        assertTrue(DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(snapshot))
    }

    @Test
    fun allows_otherSettingsPages_systemMenu_display_screenTimeout_accessibilityList_and_search() {
        val systemMenu = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("System"),
            switchNodes = emptyList(),
            fullScreenText = "system languages keyboard gestures date & time backup system update"
        )
        assertFalse(DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(systemMenu))

        val displayPage = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("Display"),
            switchNodes = listOf(AccessibilitySwitchSnapshot("Adaptive brightness", checked = true)),
            fullScreenText = "display brightness level adaptive brightness dark theme screen timeout auto-rotate screen"
        )
        assertFalse(DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(displayPage))

        val accessibilityList = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.accessibility.AccessibilitySettings",
            headerTexts = listOf("Accessibility"),
            switchNodes = emptyList(),
            fullScreenText = "accessibility downloaded apps talkback select to speak timing controls focusguard"
        )
        assertFalse(DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(accessibilityList))

        val searchPage = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("Date & time"),
            switchNodes = emptyList(),
            fullScreenText = "date & time automatic date & time set date set time",
            isSearchScreen = true
        )
        assertFalse(DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(searchPage))

        val nonSettingsApp = AccessibilityScreenSnapshot(
            packageName = "com.android.deskclock",
            className = "com.android.deskclock.DateTimeActivity",
            headerTexts = listOf("Date & time"),
            fullScreenText = "date & time set time time zone"
        )
        assertFalse(DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(nonSettingsApp))
    }
}
