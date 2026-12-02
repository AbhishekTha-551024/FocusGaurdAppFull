package com.focusguard.app.feature.mindful.ui

import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.policy.DelayChallengePolicy
import com.focusguard.app.domain.policy.MindfulTimingPolicy

data class MindfulAppsUiState(
    val breathSeconds: Int = MindfulTimingPolicy.DEFAULT_BREATH_SECONDS,
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val mindfulApps: List<AppInfo> = emptyList(),
    val availableApps: List<AppInfo> = emptyList(),
    val pendingRemovePackages: Set<String> = emptySet(),
    val activeChallenge: ActiveChallengeState? = null,
    val isChallengeActive: Boolean = false,
    val challengeType: ChallengeType = ChallengeType.TYPING,
    val commitmentSentence: String = "",
    val pendingAccountabilityApp: AppInfo? = null,
    val pendingConfirmAddApp: AppInfo? = null
) {
    val activeChallengeType: ChallengeType
        get() = DelayChallengePolicy.resolveEffectiveChallengeType(
            configuredType = challengeType,
            activeChallenge = activeChallenge,
            pendingKeys = pendingRemovePackages.mapTo(mutableSetOf()) {
                DelayChallengePolicy.pendingKey(ChangeType.REMOVE_MINDFUL_APP, it)
            }
        )
}
