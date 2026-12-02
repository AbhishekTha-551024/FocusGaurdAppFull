package com.focusguard.app.ui.challenge

import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.feature.schedules.ui.ScheduleUiState
import com.focusguard.app.feature.timelimits.ui.TimeLimitUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class LimitsWaitingChallengeStateTest {

    @Test
    fun timeLimitPendingDisableOrLowerCoercesChallengeToDelay() {
        val disableTarget = ActiveChallengeState(
            changeType = ChangeType.DISABLE_LIMIT,
            targetId = "com.example.social",
            targetName = "Social",
            description = "remove daily limit for Social"
        )
        val lowerTarget = ActiveChallengeState(
            changeType = ChangeType.LOWER_LIMIT,
            targetId = "com.example.games",
            targetName = "Games",
            targetPayload = "60",
            description = "change daily limit for Games"
        )
        val state = TimeLimitUiState(
            challengeType = ChallengeType.TYPING,
            pendingLimitChangeTypes = mapOf(
                "com.example.social" to ChangeType.DISABLE_LIMIT,
                "com.example.games" to ChangeType.LOWER_LIMIT
            )
        )

        assertEquals(ChallengeType.DELAY, state.copy(activeChallenge = disableTarget).activeChallengeType)
        assertEquals(ChallengeType.DELAY, state.copy(activeChallenge = lowerTarget).activeChallengeType)
        assertEquals(
            ChallengeType.TYPING,
            state.copy(
                activeChallenge = disableTarget.copy(changeType = ChangeType.LOWER_LIMIT),
            ).activeChallengeType
        )
        assertEquals(
            ChallengeType.TYPING,
            state.copy(activeChallenge = disableTarget, pendingLimitChangeTypes = emptyMap()).activeChallengeType
        )
    }

    @Test
    fun schedulePendingDisableOrDeleteCoercesChallengeToDelay() {
        val disableTarget = ActiveChallengeState(
            changeType = ChangeType.DISABLE_SCHEDULE,
            targetId = "12",
            targetName = "Focus Block",
            description = "disable schedule 'Focus Block'"
        )
        val deleteTarget = ActiveChallengeState(
            changeType = ChangeType.DELETE_SCHEDULE,
            targetId = "15",
            targetName = "Evening Block",
            description = "delete schedule 'Evening Block'"
        )
        val state = ScheduleUiState(
            challengeType = ChallengeType.TYPING,
            pendingScheduleChangeTypes = mapOf(
                "12" to ChangeType.DISABLE_SCHEDULE,
                "15" to ChangeType.DELETE_SCHEDULE
            )
        )

        assertEquals(ChallengeType.DELAY, state.copy(activeChallenge = disableTarget).activeChallengeType)
        assertEquals(ChallengeType.DELAY, state.copy(activeChallenge = deleteTarget).activeChallengeType)
        assertEquals(
            ChallengeType.TYPING,
            state.copy(activeChallenge = disableTarget.copy(targetId = "99")).activeChallengeType
        )
    }
}
