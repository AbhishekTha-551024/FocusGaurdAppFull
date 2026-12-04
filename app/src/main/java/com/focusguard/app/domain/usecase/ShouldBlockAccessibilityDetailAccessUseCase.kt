package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.policy.AccessibilityDisableDecision
import com.focusguard.app.domain.policy.AccessibilityDisablePolicy
import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import javax.inject.Inject

/**
 * Evaluates whether FocusGuard's Accessibility Service detail screen should be blocked before the
 * toggle switch can be reached, using the single protection state snapshot.
 */
class ShouldBlockAccessibilityDetailAccessUseCase @Inject constructor(
    private val stateProvider: UninstallProtectionStateProvider
) {
    operator fun invoke(
        isFocusGuardAccessibilityEnabled: Boolean,
        isFocusGuardServiceDetailScreen: Boolean,
        isAuthorizedTeardown: Boolean,
        isWithinOnboardingOrActivationGrace: Boolean,
        isWithinEnableSettleWindow: Boolean = false
    ): AccessibilityDisableDecision {
        val snapshot = stateProvider.currentUninstallProtectionState()
        return AccessibilityDisablePolicy.evaluate(
            isProtectionEnabled = snapshot.isEnabled,
            isTimedLockExpired = snapshot.isTimedLockExpired,
            isFocusGuardAccessibilityEnabled = isFocusGuardAccessibilityEnabled,
            isFocusGuardServiceDetailScreen = isFocusGuardServiceDetailScreen,
            isAuthorizedTeardown = isAuthorizedTeardown,
            isWithinOnboardingOrActivationGrace = isWithinOnboardingOrActivationGrace,
            isWithinEnableSettleWindow = isWithinEnableSettleWindow
        )
    }
}
