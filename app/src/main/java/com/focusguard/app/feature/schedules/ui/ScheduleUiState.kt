package com.focusguard.app.feature.schedules.ui

import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.database.entity.PendingChangeEntity
import com.focusguard.app.core.database.entity.ScheduleEntity
import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.policy.DelayChallengePolicy

data class ScheduleUiState(
    val schedules: List<ScheduleEntity> = emptyList(),
    val installedApps: List<AppInfo> = emptyList(),
    val isAddDialogOpen: Boolean = false,
    val isLoading: Boolean = false,
    val pendingChanges: List<PendingChangeEntity> = emptyList(),
    val pendingScheduleChangeTypes: Map<String, ChangeType> = emptyMap(),
    val activeChallenge: ActiveChallengeState? = null,
    val isChallengeActive: Boolean = false,
    val challengeType: ChallengeType = ChallengeType.TYPING,
    val commitmentSentence: String = "",
    val timeDelayHours: Int = 24,
    val pendingAccountabilitySchedule: PendingAccountabilitySchedule? = null,
    val errorMessage: String? = null
) {
    val activeChallengeType: ChallengeType
        get() = DelayChallengePolicy.resolveEffectiveChallengeType(
            configuredType = challengeType,
            activeChallenge = activeChallenge,
            pendingKeys = pendingScheduleChangeTypes.entries.mapTo(mutableSetOf()) { (targetId, type) ->
                DelayChallengePolicy.pendingKey(type, targetId)
            }
        )
}
