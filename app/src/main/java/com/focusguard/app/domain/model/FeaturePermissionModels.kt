package com.focusguard.app.domain.model

/**
 * Pure Kotlin domain representation of OS capabilities required by FocusGuard features.
 */
enum class GuardCapability {
    ACCESSIBILITY,
    OVERLAY,
    USAGE_ACCESS,
    DEVICE_ADMIN,
    NOTIFICATIONS,
    BATTERY_OPTIMIZATION,
    OEM_BACKGROUND
}

/**
 * Every user-facing feature that can be gated by Just-In-Time capability checks.
 */
enum class FocusFeature(val featureId: String) {
    APP_BLOCKING("app_blocking"),
    REELS_BLOCKING("reels_blocking"),
    KEYWORD_BLOCKING("keyword_blocking"),
    ADULT_CONTENT("adult_content"),
    UNSUPPORTED_BROWSERS("unsupported_browsers"),
    AUTO_BLOCK_NEW_APPS("auto_block"),
    TIME_LIMITS("time_limits"),
    SCHEDULES("schedules"),
    DEEP_FOCUS("deep_focus"),
    MINDFUL_PAUSE("mindful_pause"),
    UNINSTALL_PROTECTION("uninstall_protection"),
    NOTIFICATIONS_ALERTS("notifications"),
    BACKGROUND_RELIABILITY("background_reliability");

    companion object {
        fun fromFeatureId(id: String): FocusFeature = when (id.lowercase()) {
            "shorts_reels", "instagram", "facebook", "youtube", "reels_blocking" -> REELS_BLOCKING
            "incognito", "keyword_blocking" -> KEYWORD_BLOCKING
            "adult_content" -> ADULT_CONTENT
            "unsupported_browsers" -> UNSUPPORTED_BROWSERS
            "auto_block" -> AUTO_BLOCK_NEW_APPS
            "time_limits" -> TIME_LIMITS
            "schedules" -> SCHEDULES
            "deep_focus" -> DEEP_FOCUS
            "mindful_pause" -> MINDFUL_PAUSE
            "uninstall_protection" -> UNINSTALL_PROTECTION
            "notifications" -> NOTIFICATIONS_ALERTS
            "background_reliability" -> BACKGROUND_RELIABILITY
            else -> APP_BLOCKING
        }
    }
}

object RequiredCapabilitiesForFeature {
    fun forFeature(feature: FocusFeature): List<GuardCapability> = when (feature) {
        FocusFeature.APP_BLOCKING,
        FocusFeature.REELS_BLOCKING,
        FocusFeature.KEYWORD_BLOCKING,
        FocusFeature.ADULT_CONTENT,
        FocusFeature.UNSUPPORTED_BROWSERS,
        FocusFeature.AUTO_BLOCK_NEW_APPS,
        FocusFeature.SCHEDULES,
        FocusFeature.DEEP_FOCUS,
        FocusFeature.MINDFUL_PAUSE -> listOf(
            GuardCapability.ACCESSIBILITY,
            GuardCapability.OVERLAY
        )
        FocusFeature.TIME_LIMITS -> listOf(
            GuardCapability.ACCESSIBILITY,
            GuardCapability.OVERLAY,
            GuardCapability.USAGE_ACCESS
        )
        FocusFeature.UNINSTALL_PROTECTION -> listOf(
            GuardCapability.ACCESSIBILITY,
            GuardCapability.OVERLAY,
            GuardCapability.DEVICE_ADMIN
        )
        FocusFeature.NOTIFICATIONS_ALERTS -> listOf(GuardCapability.NOTIFICATIONS)
        FocusFeature.BACKGROUND_RELIABILITY -> listOf(GuardCapability.BATTERY_OPTIMIZATION)
    }
}

sealed interface PermissionGateResult {
    data object Granted : PermissionGateResult
    data class NeedsRationale(val missing: List<GuardCapability>) : PermissionGateResult
    data class NeedsSettings(
        val missing: List<GuardCapability>,
        val showRestrictedSettingsHint: Boolean = false
    ) : PermissionGateResult
    data class BlockedByOs(val reason: String) : PermissionGateResult
}
