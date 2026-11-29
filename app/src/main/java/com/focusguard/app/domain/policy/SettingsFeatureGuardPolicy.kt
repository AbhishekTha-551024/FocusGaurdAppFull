package com.focusguard.app.domain.policy

enum class SettingsFeatureGuardMatch {
    NONE,
    DATE_TIME_SETTINGS,
    SPECIAL_APP_ACCESS_FOCUSGUARD,
    USERS_OR_RESET_OR_DEFAULT_HOME
}

/**
 * Pure-Kotlin structural + multi-locale policy for OS Settings screens that can weaken or bypass
 * FocusGuard (T9 Date & Time in strict mode, S6 Special App Access targeting FocusGuard,
 * S7 Add User/Guest, Default Home, and Reset Options).
 */
object SettingsFeatureGuardPolicy {

    private val DATE_TIME_CLASSES = listOf(
        "DateTimeSettings",
        "ZonePicker",
        "SetDate",
        "SetTime"
    )

    private val DATE_TIME_TEXTS = listOf(
        "date & time",
        "date and time",
        "set date",
        "set time",
        "automatic date & time",
        "दिनांक और समय",
        "التاريخ والوقت"
    )

    private val SPECIAL_ACCESS_CLASSES = listOf(
        "DrawOverlayDetails",
        "ManageOverlayPermission",
        "UsageAccessDetails",
        "NotificationAccessDetails",
        "AppBatterySettings",
        "InstalledAppDetailsTop"
    )

    private val SPECIAL_ACCESS_TEXTS = listOf(
        "display over other apps",
        "appear on top",
        "usage access",
        "usage data access",
        "notification access",
        "allow display over other apps",
        "pause app activity if unused",
        "remove permissions and free up space",
        "अन्य ऐप्स के ऊपर दिखाएं",
        "الظهور فوق التطبيقات الأخرى"
    )

    private val USERS_RESET_DEFAULT_CLASSES = listOf(
        "UserSettings",
        "MasterClear",
        "ResetDashboardFragment",
        "ManageDefaultApps"
    )

    private val USERS_RESET_DEFAULT_TEXTS = listOf(
        "add user",
        "add guest",
        "erase all data",
        "factory reset",
        "reset app preferences",
        "default home app",
        "home app",
        "उपयोगकर्ता जोड़ें",
        "फ़ैक्टरी रीसेट",
        "إضافة مستخدم",
        "إعادة ضبط المصنع"
    )

    fun evaluate(
        className: String,
        visibleText: String,
        targetsFocusGuard: Boolean,
        isProtectionActive: Boolean,
        isStrictModeActive: Boolean
    ): SettingsFeatureGuardMatch {
        if (!isProtectionActive && !isStrictModeActive) return SettingsFeatureGuardMatch.NONE
        val lowerText = visibleText.lowercase()

        // T9: Date & Time guarded in strict mode only
        if (isStrictModeActive) {
            if (DATE_TIME_CLASSES.any { className.contains(it, ignoreCase = true) } ||
                DATE_TIME_TEXTS.any { lowerText.contains(it) }
            ) {
                return SettingsFeatureGuardMatch.DATE_TIME_SETTINGS
            }
        }

        // S6: Special app access / battery / hibernation targeting FocusGuard
        if (isProtectionActive && targetsFocusGuard) {
            if (SPECIAL_ACCESS_CLASSES.any { className.contains(it, ignoreCase = true) } &&
                SPECIAL_ACCESS_TEXTS.any { lowerText.contains(it) }
            ) {
                return SettingsFeatureGuardMatch.SPECIAL_APP_ACCESS_FOCUSGUARD
            }
        }

        // S7: Users/Guest, Reset Options, Default Home App
        if (isProtectionActive) {
            if (USERS_RESET_DEFAULT_CLASSES.any { className.contains(it, ignoreCase = true) } ||
                USERS_RESET_DEFAULT_TEXTS.any { lowerText.contains(it) }
            ) {
                return SettingsFeatureGuardMatch.USERS_OR_RESET_OR_DEFAULT_HOME
            }
        }

        return SettingsFeatureGuardMatch.NONE
    }
}
