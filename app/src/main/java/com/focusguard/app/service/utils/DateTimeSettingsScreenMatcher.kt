package com.focusguard.app.service.utils

import com.focusguard.app.core.common.constants.OemPackages

/**
 * Pure Kotlin layered matcher for the system Date & time settings screen across AOSP and OEM skins.
 * Must NEVER match Settings search, Settings > System menu, Display / Screen timeout,
 * Accessibility list, Battery, Wi-Fi, or App Info.
 */
object DateTimeSettingsScreenMatcher {

    private val CLASS_INDICATORS = listOf(
        "DateTime",
        "DateAndTime"
    )

    private val EXCLUDED_CLASSES = listOf(
        "AccessibilitySettings",
        "DeviceAdmin",
        "InstalledAppDetails",
        "AppInfo",
        "DisplaySettings",
        "ScreenTimeout",
        "Battery",
        "WifiSettings",
        "NetworkDashboard"
    )

    private val PAGE_EXCLUSION_TEXTS = listOf(
        "downloaded services",
        "downloaded apps",
        "installed services",
        "accessibility shortcuts",
        "talkback",
        "screen timeout",
        "adaptive brightness",
        "brightness level",
        "battery usage",
        "saved networks",
        "force stop",
        "clear storage",
        "clear data",
        "device admin apps",
        "device administrators",
        "डाउनलोड की गई सेवाएं",
        "डिवाइस एडमिन ऐप्स",
        "फ़ोर्स स्टॉप"
    )

    private val PAGE_TITLES = listOf(
        "date & time",
        "date and time",
        "date &amp; time",
        "दिनांक और समय",
        "तारीख और समय",
        "दिनांक व समय",
        "समय और दिनांक"
    )

    private val TOGGLE_SIGNALS = listOf(
        "automatic date & time",
        "automatic date and time",
        "set time automatically",
        "use network-provided time",
        "use gps-provided time",
        "automatic time zone",
        "set time zone automatically",
        "use location to set time zone",
        "स्वचालित दिनांक और समय",
        "स्वचालित तारीख और समय",
        "स्वचालित समय",
        "स्वचालित समय क्षेत्र",
        "समय अपने आप सेट करें"
    )

    private val ROW_SIGNALS = listOf(
        "set date",
        "set time",
        "select time zone",
        "time zone",
        "use 24-hour format",
        "24-hour format",
        "दिनांक सेट करें",
        "तारीख सेट करें",
        "समय सेट करें",
        "समय क्षेत्र चुनें",
        "समय क्षेत्र",
        "टाइम ज़ोन",
        "24 घंटे का प्रारूप",
        "24-घंटे का प्रारूप"
    )

    fun isDateTimeSettingsClass(className: String): Boolean {
        if (className.isBlank()) return false
        if (EXCLUDED_CLASSES.any { className.contains(it, ignoreCase = true) }) return false
        return CLASS_INDICATORS.any { className.contains(it, ignoreCase = true) }
    }

    fun isSettingsAppPackage(packageName: String): Boolean {
        val lower = packageName.trim().lowercase()
        if (lower.isEmpty()) return false
        return OemPackages.OEM_SETTINGS_PACKAGES.any { lower == it || lower.startsWith("$it.") } ||
            PackageClassifier.isKnownSettingsPackage(lower)
    }

    fun isDateTimeSettingsScreen(snapshot: AccessibilityScreenSnapshot): Boolean {
        if (!isSettingsAppPackage(snapshot.packageName)) return false
        if (snapshot.isSearchScreen) return false

        val cls = snapshot.className
        if (EXCLUDED_CLASSES.any { cls.contains(it, ignoreCase = true) }) return false
        if (isDateTimeSettingsClass(cls)) return true

        val lowerFull = snapshot.fullScreenText.lowercase()
        if (PAGE_EXCLUSION_TEXTS.any { lowerFull.contains(it) }) return false

        val headers = snapshot.headerTexts.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val headerHasTitle = headers.any { header -> PAGE_TITLES.any { header.contains(it) } }
        val fullHasTitle = PAGE_TITLES.any { lowerFull.contains(it) }
        if (!headerHasTitle && !fullHasTitle) return false

        val switchHasDateTimeToggle = snapshot.switchNodes.any { sw ->
            val title = sw.title.trim().lowercase()
            TOGGLE_SIGNALS.any { title.contains(it) }
        }
        val toggleMatches = TOGGLE_SIGNALS.count { lowerFull.contains(it) }
        val rowMatches = ROW_SIGNALS.count { lowerFull.contains(it) }
        val totalDetailSignals = toggleMatches + rowMatches

        if (headerHasTitle && (switchHasDateTimeToggle || totalDetailSignals >= 1)) return true
        return fullHasTitle && (switchHasDateTimeToggle || totalDetailSignals >= 2)
    }
}
