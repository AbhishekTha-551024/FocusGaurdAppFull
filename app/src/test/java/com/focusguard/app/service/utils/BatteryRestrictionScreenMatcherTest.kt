package com.focusguard.app.service.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryRestrictionScreenMatcherTest {

    @Test
    fun blocks_focusGuardBatteryRestrictedClick_aospOemAndHindi() {
        val aospFocusGuardBattery = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.fuelgauge.AdvancedPowerUsageDetail",
            headerTexts = listOf("App battery usage"),
            fullScreenText = "app battery usage focusguard allow background usage unrestricted optimized restricted"
        )
        assertTrue(BatteryRestrictionScreenMatcher.isFocusGuardBatteryScreen(aospFocusGuardBattery))
        assertTrue(BatteryRestrictionScreenMatcher.isRestrictActionClick("Restricted"))
        assertTrue(BatteryRestrictionScreenMatcher.isRestrictActionClick("Don't allow"))

        val hindiFocusGuardBattery = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("बैटरी उपयोग"),
            fullScreenText = "फोकसगार्ड ऐप बैटरी उपयोग अप्रतिबंधित अनुकूलित प्रतिबंधित"
        )
        assertTrue(BatteryRestrictionScreenMatcher.isFocusGuardBatteryScreen(hindiFocusGuardBattery))
        assertTrue(BatteryRestrictionScreenMatcher.isRestrictActionClick("प्रतिबंधित"))
    }

    @Test
    fun allows_unrestrictedAndOptimizedClicksOnFocusGuardOnboarding() {
        val focusGuardBattery = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("Background power consumption management"),
            fullScreenText = "focusguard allow background usage unrestricted optimized restricted"
        )
        assertTrue(BatteryRestrictionScreenMatcher.isFocusGuardBatteryScreen(focusGuardBattery))
        assertFalse(BatteryRestrictionScreenMatcher.isRestrictActionClick("Unrestricted"))
        assertFalse(BatteryRestrictionScreenMatcher.isRestrictActionClick("Optimized"))
        assertFalse(BatteryRestrictionScreenMatcher.isRestrictActionClick("Allow background usage"))
        assertFalse(BatteryRestrictionScreenMatcher.isRestrictActionClick("अप्रतिबंधित"))
        assertFalse(BatteryRestrictionScreenMatcher.isRestrictActionClick("अनुकूलित"))
    }

    @Test
    fun allows_otherAppsBatteryOverlayPagesAndSystemBatterySaver() {
        val otherAppBattery = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.fuelgauge.AdvancedPowerUsageDetail",
            headerTexts = listOf("App battery usage"),
            fullScreenText = "app battery usage instagram unrestricted optimized restricted"
        )
        assertFalse(BatteryRestrictionScreenMatcher.isFocusGuardBatteryScreen(otherAppBattery))

        val otherAppOverlay = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.SubSettings",
            headerTexts = listOf("Display over other apps"),
            fullScreenText = "display over other apps instagram allow display over other apps"
        )
        assertFalse(BatteryRestrictionScreenMatcher.isFocusGuardBatteryScreen(otherAppOverlay))

        val systemBatterySaver = AccessibilityScreenSnapshot(
            packageName = "com.android.settings",
            className = "com.android.settings.fuelgauge.BatterySaverSettings",
            headerTexts = listOf("Battery Saver"),
            fullScreenText = "battery saver turn on now standard battery saver super battery saver"
        )
        assertFalse(BatteryRestrictionScreenMatcher.isFocusGuardBatteryScreen(systemBatterySaver))
    }

    @Test
    fun blocks_vivoIqooPowerSavingRestrict_and_allows_smartOrDontRestrict() {
        val vivoBatteryUsage = AccessibilityScreenSnapshot(
            packageName = "com.iqoo.powersaving",
            className = "com.iqoo.powersaving.fuelgauge.PowerUsageSummaryActivity",
            headerTexts = listOf("Battery usage details"),
            fullScreenText = "battery usage details focusguard background power control foreground usage"
        )
        assertTrue(BatteryRestrictionScreenMatcher.isFocusGuardBatteryScreen(vivoBatteryUsage))
        assertTrue(BatteryRestrictionScreenMatcher.isRestrictActionClick("Restrict background power usage"))
        assertFalse(BatteryRestrictionScreenMatcher.isRestrictActionClick("Don't restrict background power usage"))
        assertFalse(BatteryRestrictionScreenMatcher.isRestrictActionClick("Smart control"))
    }
}
