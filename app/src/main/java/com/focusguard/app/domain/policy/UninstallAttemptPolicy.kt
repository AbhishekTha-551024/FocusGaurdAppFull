package com.focusguard.app.domain.policy

/**
 * Reason an uninstall or tamper attempt targeting FocusGuard was blocked.
 * Pure Kotlin: zero android.* dependencies.
 */
enum class UninstallBlockReason {
    LAUNCHER_POPUP,
    LAUNCHER_HIDE_APPS,
    SETTINGS_APP_INFO_OR_UNINSTALL
}

/**
 * Snapshot of uninstall-protection state read from the single repository source of truth.
 */
data class UninstallProtectionSnapshot(
    val isEnabled: Boolean,
    val isTimedLockExpired: Boolean
)

/**
 * Decision produced by [UninstallAttemptPolicy].
 */
sealed class UninstallAttemptDecision {
    data class Block(val reason: UninstallBlockReason) : UninstallAttemptDecision()
    object Allow : UninstallAttemptDecision()
}

/**
 * Pure domain policy governing whether an interaction targeting FocusGuard uninstall,
 * launcher shortcut popup, App Info, or hide-apps must be blocked.
 */
object UninstallAttemptPolicy {

    fun evaluate(
        isUninstallProtectionEnabled: Boolean,
        isDeviceAdminActive: Boolean,
        isTimedLockExpired: Boolean,
        isLauncherPopupForFocusGuard: Boolean,
        isLauncherHideAppsForFocusGuard: Boolean = false,
        isAppInfoOrUninstallScreen: Boolean = false
    ): UninstallAttemptDecision {
        if (!isUninstallProtectionEnabled || !isDeviceAdminActive || isTimedLockExpired) {
            return UninstallAttemptDecision.Allow
        }

        return when {
            isLauncherPopupForFocusGuard ->
                UninstallAttemptDecision.Block(UninstallBlockReason.LAUNCHER_POPUP)
            isLauncherHideAppsForFocusGuard ->
                UninstallAttemptDecision.Block(UninstallBlockReason.LAUNCHER_HIDE_APPS)
            isAppInfoOrUninstallScreen ->
                UninstallAttemptDecision.Block(UninstallBlockReason.SETTINGS_APP_INFO_OR_UNINSTALL)
            else -> UninstallAttemptDecision.Allow
        }
    }
}
