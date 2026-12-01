package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.policy.BatteryRestrictionDecision
import com.focusguard.app.domain.policy.BatteryRestrictionPolicy
import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import javax.inject.Inject

/**
 * Evaluates whether a click on "Restricted" on FocusGuard's battery settings page should be blocked.
 */
class ShouldBlockBatteryRestrictionUseCase @Inject constructor(
    private val stateProvider: UninstallProtectionStateProvider
) {
    operator fun invoke(
        isDeepFocusSessionActive: Boolean,
        isAuthorizedTeardown: Boolean,
        isWithinOnboardingOrActivationGrace: Boolean,
        isFocusGuardBatteryScreen: Boolean,
        isRestrictActionClicked: Boolean
    ): BatteryRestrictionDecision {
        val snapshot = stateProvider.currentUninstallProtectionState()
        return BatteryRestrictionPolicy.evaluate(
            isUninstallProtectionEnabled = snapshot.isEnabled,
            isTimedLockExpired = snapshot.isTimedLockExpired,
            isDeepFocusSessionActive = isDeepFocusSessionActive,
            isAuthorizedTeardown = isAuthorizedTeardown,
            isWithinOnboardingOrActivationGrace = isWithinOnboardingOrActivationGrace,
            isFocusGuardBatteryScreen = isFocusGuardBatteryScreen,
            isRestrictActionClicked = isRestrictActionClicked
        )
    }
}
