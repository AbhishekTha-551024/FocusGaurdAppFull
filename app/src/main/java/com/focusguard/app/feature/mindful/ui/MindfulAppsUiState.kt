package com.focusguard.app.feature.mindful.ui

import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.AppInfo

import com.focusguard.app.domain.policy.MindfulTimingPolicy

data class MindfulAppsUiState(
    val breathSeconds: Int = MindfulTimingPolicy.DEFAULT_BREATH_SECONDS,
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val mindfulApps: List<AppInfo> = emptyList(),
    val allowancesByPackage: Map<String, Int> = emptyMap(),
    val availableApps: List<AppInfo> = emptyList(),
    val activeChallenge: ActiveChallengeState? = null,
    val isChallengeActive: Boolean = false,
    val challengeType: ChallengeType = ChallengeType.TYPING,
    val commitmentSentence: String = "",
    val pendingAccountabilityApp: AppInfo? = null,
    val pendingConfirmAddApp: AppInfo? = null
)
