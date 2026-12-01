package com.focusguard.app.domain.model

/**
 * Privacy-safe audit summary formatting for [BlockReason].
 * NEVER includes raw user keywords, search queries, URLs, hostnames, or page text.
 */
internal fun BlockReason.toAuditSummary(): String {
    val pkg = sourceApp?.packageName.orEmpty().ifBlank { "none" }
    return when (this) {
        is BlockReason.UninstallProtection.LauncherLongPressPopup -> "UNINSTALL_LAUNCHER_POPUP($action)|pkg=$pkg"
        is BlockReason.UninstallProtection.LauncherDragUninstall -> "UNINSTALL_LAUNCHER_DRAG|pkg=$pkg"
        is BlockReason.UninstallProtection.AppInfoScreen -> "UNINSTALL_APP_INFO($action)|pkg=$pkg"
        is BlockReason.UninstallProtection.UninstallDialog -> "UNINSTALL_DIALOG|pkg=$pkg"
        is BlockReason.UninstallProtection.SettingsForceStopOrClearData -> "SETTINGS_DESTRUCTIVE($action)|pkg=$pkg"
        is BlockReason.DeviceAdminDeactivation -> "DEVICE_ADMIN(clicked=$deactivateClicked)|pkg=$pkg"
        is BlockReason.AccessibilityDisableAttempt -> "ACCESSIBILITY_TAMPER($surface)|pkg=$pkg"
        is BlockReason.SettingsTamper.HideAppsBlocked -> "HIDE_APPS(settings=$inSystemSettings)|pkg=$pkg"
        is BlockReason.SettingsTamper.ClockTamperDetected -> "CLOCK_TAMPER|pkg=$pkg"
        is BlockReason.SettingsTamper.DateTimeSettingsBlocked -> "DATE_TIME_SETTINGS_BLOCKED|pkg=$pkg"
        is BlockReason.SettingsTamper.BatteryRestrictionBlocked -> "BATTERY_RESTRICTION_BLOCKED|pkg=$pkg"
        is BlockReason.KeywordDetected -> "KEYWORD_BLOCK(surface=$surface,src=$matchSource,rule=${ruleCode ?: "USER"})|pkg=$pkg"
        is BlockReason.AdultSite -> "ADULT_SITE(surface=$surface,cat=$category)|pkg=$pkg"
        is BlockReason.UnsupportedBrowser -> "UNSUPPORTED_BROWSER|pkg=$pkg"
        is BlockReason.IncognitoBlocked -> "INCOGNITO_BLOCK|pkg=$pkg"
        is BlockReason.ReelsOrShortsBlocked -> "SHORT_REEL($platform,$surface)|pkg=$pkg"
        is BlockReason.HardBlockedApp -> "APP_BLOCK(split=$inSplitScreen)|pkg=$pkg"
        is BlockReason.TimeLimitReached -> "TIME_LIMIT(limit=${limitMinutes}m,split=$inSplitScreen)|pkg=$pkg"
        is BlockReason.ScheduleBlock -> "SCHEDULE_BLOCK(split=$inSplitScreen)|pkg=$pkg"
        is BlockReason.DeepFocusOrLockdown -> "DEEP_FOCUS(split=$inSplitScreen)|pkg=$pkg"
        is BlockReason.MindfulPause -> "MINDFUL_PAUSE|pkg=$pkg"
        is BlockReason.MindfulAllowanceEnded -> "MINDFUL_ALLOWANCE_ENDED(${allowanceMinutes}m)|pkg=$pkg"
        is BlockReason.AntiCloner -> "ANTI_CLONER($detectionSource)|pkg=$pkg"
        is BlockReason.NewAppInstallBlock -> "NEW_APP_AUTO_BLOCK|pkg=$pkg"
        BlockReason.OverlayPreview -> "OVERLAY_PREVIEW"
    }
}
