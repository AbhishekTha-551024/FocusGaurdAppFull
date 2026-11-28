package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.policy.DeviceAdminDeactivationDecision
import com.focusguard.app.domain.policy.DeviceAdminDeactivationPolicy
import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import javax.inject.Inject

/**
 * Evaluates whether the current Settings Device Admin screen is trying to deactivate FocusGuard's
 * active Device Admin while Uninstall Protection is armed.
 */
class ShouldBlockDeviceAdminDeactivationUseCase @Inject constructor(
    private val stateProvider: UninstallProtectionStateProvider
) {
    operator fun invoke(
        isDeviceAdminActive: Boolean,
        isWithinActivationGraceWindow: Boolean,
        isAuthorizedTeardown: Boolean,
        isFocusGuardDeviceAdminDetailScreen: Boolean
    ): DeviceAdminDeactivationDecision {
        val snapshot = stateProvider.currentUninstallProtectionState()
        return DeviceAdminDeactivationPolicy.evaluate(
            isUninstallProtectionEnabled = snapshot.isEnabled,
            isTimedLockExpired = snapshot.isTimedLockExpired,
            isDeviceAdminActive = isDeviceAdminActive,
            isWithinActivationGraceWindow = isWithinActivationGraceWindow,
            isAuthorizedTeardown = isAuthorizedTeardown,
            isFocusGuardDeviceAdminDetailScreen = isFocusGuardDeviceAdminDetailScreen
        )
    }
}
