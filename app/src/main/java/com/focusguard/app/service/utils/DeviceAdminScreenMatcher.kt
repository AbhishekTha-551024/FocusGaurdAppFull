package com.focusguard.app.service.utils

/**
 * Pure Kotlin matcher for detecting ONLY FocusGuard's Device Admin detail / deactivation screen
 * across AOSP and OEM Settings apps without false-triggering on the Device Admin list screen
 * (`DeviceAdminSettings`) or on another app's Device Admin screen.
 */
object DeviceAdminScreenMatcher {

    private val LIST_CLASS_INDICATORS = listOf(
        "DeviceAdminSettings",
        "DeviceAdminList",
        "AdminSettings"
    )

    private val LIST_SCREEN_TEXT_EXCLUSIONS = listOf(
        "device admin apps",
        "device administrators",
        "no active device admins"
    )

    private val STRONG_DEACTIVATE_PHRASES = listOf(
        "deactivate this device admin",
        "remove active administrator",
        "remove device admin",
        "cancel and uninstall",
        "निष्क्रिय करें",
        "desactivar",
        "désactiver",
        "deaktivieren",
        "desativar",
        "nonaktifkan"
    )

    private val DEACTIVATE_ACTION_CUES = listOf(
        "deactivate",
        "deactivate this device admin",
        "remove active administrator",
        "remove device admin",
        "cancel and uninstall",
        "this administrator is active",
        "active device admin",
        // Hindi
        "निष्क्रिय करें",
        "डिवाइस एडमिन को निष्क्रिय",
        "हटाएं",
        // Spanish
        "desactivar",
        "este administrador está activo",
        // French
        "désactiver",
        // German
        "deaktivieren",
        // Portuguese
        "desativar",
        // Indonesian / Malay
        "nonaktifkan",
        // Turkish
        "devre dışı bırak",
        // Arabic
        "إلغاء التفعيل"
    )

    /**
     * Structural class check for the per-app Device Admin detail dialog/activity (`DeviceAdminAdd`)
     * used across AOSP, Pixel, Samsung, Xiaomi, Oppo/Realme/OnePlus, Motorola, Nothing, Vivo.
     */
    fun isDeviceAdminDetailClass(className: String): Boolean {
        if (className.isBlank()) return false
        if (LIST_CLASS_INDICATORS.any { className.contains(it, ignoreCase = true) }) return false
        return className.contains("DeviceAdminAdd", ignoreCase = true) ||
            (className.contains("DeviceAdmin", ignoreCase = true) &&
                !className.contains("Settings", ignoreCase = true) &&
                !className.contains("List", ignoreCase = true))
    }

    /** True when the event class name belongs to a Device Admin list screen rather than detail. */
    fun isDeviceAdminListClass(className: String): Boolean =
        className.isNotBlank() && LIST_CLASS_INDICATORS.any { className.contains(it, ignoreCase = true) }

    /** Multi-locale fallback cue indicating a Device Admin detail / deactivation screen or action. */
    fun hasDeactivationDetailCue(screenText: String, clickedText: String = ""): Boolean {
        val combined = "$screenText $clickedText".lowercase()
        return DEACTIVATE_ACTION_CUES.any { combined.contains(it) }
    }

    /**
     * Returns true ONLY when the screen is FocusGuard's Device Admin detail screen (structural
     * signal first: `DeviceAdminAdd` detail class + `targetsFocusGuard` + active admin; text cue
     * fallback second when OEM window class is obscured and list-class signals are absent).
     */
    fun isFocusGuardDeviceAdminDetailScreen(
        className: String,
        screenText: String,
        targetsFocusGuard: Boolean,
        isDeviceAdminActive: Boolean,
        clickedDeactivateAction: Boolean
    ): Boolean {
        if (!targetsFocusGuard || !isDeviceAdminActive) return false
        if (isDeviceAdminListClass(className)) return false

        // Structural signal first: DeviceAdminAdd detail activity targeting FocusGuard.
        if (isDeviceAdminDetailClass(className)) return true

        // Fallback when OEM wraps DeviceAdminAdd in a generic container/dialog window class:
        // still refuse Device Admin list screens even when wrapped in FrameLayout.
        val lowerText = screenText.lowercase()
        val hasListText = LIST_SCREEN_TEXT_EXCLUSIONS.any { lowerText.contains(it) }
        val hasStrongDeactivate = STRONG_DEACTIVATE_PHRASES.any { lowerText.contains(it) }
        if (hasListText && !clickedDeactivateAction && !hasStrongDeactivate) return false

        return hasDeactivationDetailCue(screenText)
    }
}
