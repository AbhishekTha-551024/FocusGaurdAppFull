package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.policy.DateTimeSettingsDecision
import com.focusguard.app.domain.policy.DateTimeSettingsPolicy
import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import javax.inject.Inject

/**
 * Evaluates whether opening the system Date & time settings screen should be blocked based on
 * current Uninstall Protection state, Deep Focus session state, and automatic time configuration.
 */
class ShouldBlockDateTimeSettingsUseCase @Inject constructor(
    private val stateProvider: UninstallProtectionStateProvider
) {
    operator fun invoke(
        isDeepFocusSessionActive: Boolean,
        isAutoTimeEnabled: Boolean,
        isAuthorizedTeardown: Boolean,
        isDateTimeScreen: Boolean
    ): DateTimeSettingsDecision {
        val snapshot = stateProvider.currentUninstallProtectionState()
        return DateTimeSettingsPolicy.evaluate(
            isUninstallProtectionEnabled = snapshot.isEnabled,
            isTimedLockExpired = snapshot.isTimedLockExpired,
            isDeepFocusSessionActive = isDeepFocusSessionActive,
            isAutoTimeEnabled = isAutoTimeEnabled,
            isAuthorizedTeardown = isAuthorizedTeardown,
            isDateTimeScreen = isDateTimeScreen
        )
    }
}
