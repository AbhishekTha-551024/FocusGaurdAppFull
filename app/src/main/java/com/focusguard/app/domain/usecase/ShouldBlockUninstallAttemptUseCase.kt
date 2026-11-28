package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.policy.UninstallAttemptDecision
import com.focusguard.app.domain.policy.UninstallAttemptPolicy
import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import javax.inject.Inject

/**
 * Evaluates whether a launcher popup, hide-apps attempt, or settings/installer uninstall screen
 * targeting FocusGuard should be blocked under the current protection state.
 *
 * Pure Kotlin (zero android.* imports).
 */
class ShouldBlockUninstallAttemptUseCase @Inject constructor(
    private val stateProvider: UninstallProtectionStateProvider
) {
    operator fun invoke(
        isDeviceAdminActive: Boolean,
        isLauncherPopupForFocusGuard: Boolean = false,
        isLauncherHideAppsForFocusGuard: Boolean = false,
        isAppInfoOrUninstallScreen: Boolean = false
    ): UninstallAttemptDecision {
        val snapshot = stateProvider.currentUninstallProtectionState()
        return UninstallAttemptPolicy.evaluate(
            isUninstallProtectionEnabled = snapshot.isEnabled,
            isDeviceAdminActive = isDeviceAdminActive,
            isTimedLockExpired = snapshot.isTimedLockExpired,
            isLauncherPopupForFocusGuard = isLauncherPopupForFocusGuard,
            isLauncherHideAppsForFocusGuard = isLauncherHideAppsForFocusGuard,
            isAppInfoOrUninstallScreen = isAppInfoOrUninstallScreen
        )
    }
}
