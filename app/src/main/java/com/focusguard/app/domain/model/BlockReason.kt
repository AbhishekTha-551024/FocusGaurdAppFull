package com.focusguard.app.domain.model

/**
 * Pure domain metadata describing the triggering app/package, free of Android Context.
 */
data class TriggerAppInfo(
    val packageName: String,
    val displayName: String = ""
) {
    fun labelOrPackage(): String = displayName.trim().ifBlank {
        packageName.trim()
            .substringAfterLast('.')
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            .ifBlank { packageName }
    }
}

enum class MatchSurface {
    SEARCH_FIELD,
    URL_BAR,
    PAGE_TEXT,
    PAGE_TITLE,
    AUTOCOMPLETE
}

enum class KeywordMatchSource {
    USER_KEYWORD,
    BUILT_IN_ADULT_PROFILE
}

enum class AdultSiteCategory {
    ADULT_DOMAIN,
    ADULT_TLD,
    DEBUG_TEST_DOMAIN
}

enum class ShortVideoPlatform {
    YOUTUBE_SHORTS,
    INSTAGRAM_REELS,
    FACEBOOK_REELS,
    SNAPCHAT_SPOTLIGHT,
    TIKTOK,
    REDDIT_SHORT_VIDEO
}

enum class ShortVideoSurface {
    REELS_TAB,
    SHORTS_TAB,
    PLAYER_FEED,
    SHARED_LINK_OR_PLAYER,
    UNKNOWN
}

enum class LauncherPopupAction {
    LONG_PRESS_MENU,
    UNINSTALL_SHORTCUT,
    CLONE_SHORTCUT
}

enum class AppInfoDestructiveAction {
    UNINSTALL,
    DISABLE
}

enum class ForceStopOrClearAction {
    FORCE_STOP,
    CLEAR_DATA
}

enum class AccessibilityTamperSurface {
    DETAIL_PAGE,
    TOGGLE_CLICK
}

enum class ClonerDetectionSource {
    CLONER_PACKAGE,
    CLONED_APP_VIEW,
    SETTINGS_DUAL_APPS,
    SPLIT_SCREEN
}

/**
 * Strongly-typed explanation carried from every block decision to the overlay presenter and UI.
 * Pure Kotlin; zero `android.*` dependencies.
 */
sealed interface BlockReason {
    val sourceApp: TriggerAppInfo?

    // ── Uninstall & Self-Protection ──────────────────────────────────────────

    sealed interface UninstallProtection : BlockReason {
        override val sourceApp: TriggerAppInfo
        data class LauncherLongPressPopup(
            override val sourceApp: TriggerAppInfo,
            val action: LauncherPopupAction = LauncherPopupAction.LONG_PRESS_MENU
        ) : UninstallProtection

        data class LauncherDragUninstall(
            override val sourceApp: TriggerAppInfo
        ) : UninstallProtection

        data class AppInfoScreen(
            override val sourceApp: TriggerAppInfo,
            val action: AppInfoDestructiveAction
        ) : UninstallProtection

        data class UninstallDialog(
            override val sourceApp: TriggerAppInfo
        ) : UninstallProtection

        data class SettingsForceStopOrClearData(
            override val sourceApp: TriggerAppInfo,
            val action: ForceStopOrClearAction
        ) : UninstallProtection
    }

    data class DeviceAdminDeactivation(
        override val sourceApp: TriggerAppInfo,
        val deactivateClicked: Boolean
    ) : BlockReason

    data class AccessibilityDisableAttempt(
        override val sourceApp: TriggerAppInfo,
        val surface: AccessibilityTamperSurface
    ) : BlockReason

    sealed interface SettingsTamper : BlockReason {
        override val sourceApp: TriggerAppInfo
        data class HideAppsBlocked(
            override val sourceApp: TriggerAppInfo,
            val inSystemSettings: Boolean
        ) : SettingsTamper

        data class ClockTamperDetected(
            override val sourceApp: TriggerAppInfo
        ) : SettingsTamper

        data class DateTimeSettingsBlocked(
            override val sourceApp: TriggerAppInfo
        ) : SettingsTamper

        data class BatteryRestrictionBlocked(
            override val sourceApp: TriggerAppInfo
        ) : SettingsTamper
    }

    // ── Content, Browser & Short-Form Filtering ──────────────────────────────

    data class KeywordDetected(
        val surface: MatchSurface,
        override val sourceApp: TriggerAppInfo,
        val matchSource: KeywordMatchSource,
        val matchedDisplay: String?,
        val ruleCode: String? = null
    ) : BlockReason

    data class AdultSite(
        val surface: MatchSurface,
        override val sourceApp: TriggerAppInfo,
        val category: AdultSiteCategory,
        val matchedHostDisplay: String? = null
    ) : BlockReason

    data class UnsupportedBrowser(
        override val sourceApp: TriggerAppInfo,
        val supportedBrowsersSummary: String
    ) : BlockReason

    data class IncognitoBlocked(
        override val sourceApp: TriggerAppInfo
    ) : BlockReason

    data class ReelsOrShortsBlocked(
        override val sourceApp: TriggerAppInfo,
        val platform: ShortVideoPlatform,
        val surface: ShortVideoSurface = ShortVideoSurface.UNKNOWN
    ) : BlockReason

    // ── App Blocking, Time Limits, Schedules & Lockdown ──────────────────────

    data class HardBlockedApp(
        override val sourceApp: TriggerAppInfo,
        val inSplitScreen: Boolean = false
    ) : BlockReason

    data class TimeLimitReached(
        override val sourceApp: TriggerAppInfo,
        val limitMinutes: Int,
        val usedMinutes: Int?,
        val resetsAtEpochMs: Long,
        val inSplitScreen: Boolean = false
    ) : BlockReason

    data class ScheduleBlock(
        override val sourceApp: TriggerAppInfo,
        val scheduleName: String,
        val endsAtHour24: Int,
        val endsAtMinute: Int,
        val inSplitScreen: Boolean = false
    ) : BlockReason

    data class DeepFocusOrLockdown(
        override val sourceApp: TriggerAppInfo,
        val remainingMillis: Long?,
        val allowedAppsHint: String? = null,
        val inSplitScreen: Boolean = false
    ) : BlockReason

    data class MindfulPause(
        override val sourceApp: TriggerAppInfo
    ) : BlockReason

    data class MindfulAllowanceEnded(
        override val sourceApp: TriggerAppInfo,
        val allowanceMinutes: Int
    ) : BlockReason

    data class AntiCloner(
        override val sourceApp: TriggerAppInfo,
        val detectionSource: ClonerDetectionSource,
        val clonedTargetApp: String? = null
    ) : BlockReason

    data class NewAppInstallBlock(
        override val sourceApp: TriggerAppInfo
    ) : BlockReason

    data object OverlayPreview : BlockReason {
        override val sourceApp: TriggerAppInfo? = null
    }

    // ── Policy & Privacy-Safe Classification ─────────────────────────────────

    fun isSelfAccessibilityProtection(): Boolean =
        this is AccessibilityDisableAttempt && surface == AccessibilityTamperSurface.TOGGLE_CLICK

    fun isExemptFromOemScanSuppression(): Boolean = when (this) {
        is UninstallProtection -> true
        is DeviceAdminDeactivation -> true
        is SettingsTamper.HideAppsBlocked -> true
        is SettingsTamper.DateTimeSettingsBlocked -> true
        is SettingsTamper.BatteryRestrictionBlocked -> true
        is AccessibilityDisableAttempt -> surface == AccessibilityTamperSurface.DETAIL_PAGE
        else -> false
    }

    fun isContentSurfaceBlock(): Boolean = when (this) {
        is KeywordDetected,
        is AdultSite,
        is IncognitoBlocked,
        is ReelsOrShortsBlocked -> true
        else -> false
    }

    fun shouldStepBackBeforeOverlay(): Boolean = this !is DeepFocusOrLockdown

    fun shouldExitToHomeAfterAttach(): Boolean = shouldStepBackBeforeOverlay()
    fun shouldSendHomeOnOverlayDismiss(requested: Boolean, wasHeld: Boolean): Boolean =
        this !is DeepFocusOrLockdown && (requested || wasHeld)

    fun shouldHoldWhileForeground(exitsToHome: Boolean): Boolean = !exitsToHome && when (this) {
        is HardBlockedApp,
        is TimeLimitReached,
        is ScheduleBlock,
        is AntiCloner,
        is NewAppInstallBlock,
        is DeepFocusOrLockdown,
        is MindfulAllowanceEnded -> true
        else -> false
    }

    fun shouldSkipDismissCooldown(holdWhileForeground: Boolean): Boolean =
        holdWhileForeground ||
            isContentSurfaceBlock() ||
            this is DeepFocusOrLockdown

    /**
     * Privacy-safe identifier for logs, Room event history, and traces.
     * NEVER includes raw user keywords, search queries, URLs, hostnames, or page text.
     */
    fun safeAuditSummary(): String = toAuditSummary()
}
