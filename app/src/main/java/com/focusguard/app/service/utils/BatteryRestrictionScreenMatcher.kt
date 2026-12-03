package com.focusguard.app.service.utils

/**
 * Pure Kotlin layered matcher for click-level detection of choosing "Restricted" on FocusGuard's
 * own battery / background power settings page.
 *
 * - Never matches other apps' battery pages.
 * - Never matches system Battery Saver.
 * - Never matches selecting Unrestricted or Optimized (even though "unrestricted" contains "restricted").
 */
object BatteryRestrictionScreenMatcher {

    private val FOCUSGUARD_LABELS = listOf(
        "focusguard",
        "फोकसगार्ड",
        "com.focusguard.digitalwellbeing",
        "com.focusguard.app"
    )

    private val BATTERY_CLASS_HINTS = listOf(
        "AppBattery",
        "PowerUsage",
        "HighPower",
        "BatteryOptimization",
        "Background",
        "PowerManage"
    )

    private val BATTERY_CONTEXT_TEXTS = listOf(
        "app battery usage",
        "battery usage",
        "battery usage details",
        "battery optimization",
        "background power control",
        "background usage",
        "background power",
        "background battery",
        "power consumption",
        "allow background",
        "restrict background",
        "high background power",
        "unrestricted",
        "optimized",
        "optimised",
        "बैटरी",
        "बैकग्राउंड",
        "पृष्ठभूमि"
    )

    private val SYSTEM_BATTERY_SAVER_EXCLUSIONS = listOf(
        "battery saver",
        "super battery saver",
        "power saving mode",
        "ultra power saving",
        "बैटरी सेवर"
    )

    private val ALLOW_OPTION_EXCLUSIONS = listOf(
        "unrestricted",
        "allow background",
        "always allow",
        "optimized",
        "optimised",
        "no restrictions",
        "don't optimize",
        "smart control",
        "don't restrict",
        "do not restrict",
        "allow background power",
        "high background power",
        "अप्रतिबंधित",
        "अनुकूलित",
        "कोई प्रतिबंध नहीं"
    )

    private val RESTRICT_CLICK_PHRASES = listOf(
        "restricted",
        "restrict",
        "background restriction",
        "don't allow",
        "do not allow",
        "prohibit",
        "disallow",
        "not allowed",
        "limit background",
        "प्रतिबंधित",
        "सीमित",
        "अनुमति न दें",
        "बैकग्राउंड में रोकें"
    )

    fun isFocusGuardBatteryScreen(snapshot: AccessibilityScreenSnapshot): Boolean {
        if (!PackageClassifier.isSettingsPackage(snapshot.packageName.lowercase())) return false
        if (snapshot.isSearchScreen) return false

        val lowerFull = snapshot.fullScreenText.lowercase()
        val headers = snapshot.headerTexts.map { it.trim().lowercase() }
        val targetsFocusGuard = FOCUSGUARD_LABELS.any { label ->
            lowerFull.contains(label) || headers.any { it.contains(label) }
        }
        if (!targetsFocusGuard) return false

        if (SYSTEM_BATTERY_SAVER_EXCLUSIONS.any { lowerFull.contains(it) } &&
            !lowerFull.contains("unrestricted") &&
            !lowerFull.contains("optimized") &&
            !lowerFull.contains("app battery usage")
        ) {
            return false
        }

        val hasBatteryClass = BATTERY_CLASS_HINTS.any { snapshot.className.contains(it, ignoreCase = true) }
        val hasBatteryContext = BATTERY_CONTEXT_TEXTS.any { lowerFull.contains(it) }
        return hasBatteryClass || hasBatteryContext
    }

    fun isRestrictActionClick(clickedText: String): Boolean {
        val lower = clickedText.trim().lowercase()
        if (lower.isEmpty()) return false
        if (ALLOW_OPTION_EXCLUSIONS.any { lower.contains(it) }) return false
        return RESTRICT_CLICK_PHRASES.any { lower.contains(it) }
    }
}
