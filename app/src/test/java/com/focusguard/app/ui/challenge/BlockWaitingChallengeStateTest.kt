package com.focusguard.app.ui.challenge

import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.feature.appblocker.ui.AppBlockerUiState
import com.focusguard.app.feature.keywordblocker.ui.KeywordBlockerUiState
import com.focusguard.app.feature.mindful.ui.MindfulAppsUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class BlockWaitingChallengeStateTest {

    @Test
    fun appBlockerPendingUnblockCoercesChallengeToDelay() {
        val target = ActiveChallengeState(
            changeType = ChangeType.UNBLOCK_APP,
            targetId = "com.example.video",
            targetName = "Video",
            description = "unblock Video"
        )
        val state = AppBlockerUiState(
            challengeType = ChallengeType.TYPING,
            activeChallenge = target,
            pendingUnblockPackages = setOf("com.example.video")
        )

        assertEquals(ChallengeType.DELAY, state.activeChallengeType)
        assertEquals(ChallengeType.TYPING, state.copy(pendingUnblockPackages = emptySet()).activeChallengeType)
        assertEquals(
            ChallengeType.TYPING,
            state.copy(activeChallenge = target.copy(targetId = "com.other.app")).activeChallengeType
        )
    }

    @Test
    fun keywordBlockerPendingDeleteCoercesChallengeToDelay() {
        val target = ActiveChallengeState(
            changeType = ChangeType.DELETE_KEYWORD,
            targetId = "17",
            targetName = "example.com",
            description = "unblock website 'example.com'"
        )
        val state = KeywordBlockerUiState(
            challengeType = ChallengeType.TYPING,
            activeChallenge = target,
            pendingDeleteKeywordIds = setOf("17")
        )

        assertEquals(ChallengeType.DELAY, state.activeChallengeType)
        assertEquals(ChallengeType.TYPING, state.copy(pendingDeleteKeywordIds = emptySet()).activeChallengeType)
    }

    @Test
    fun mindfulAppsPendingRemoveCoercesChallengeToDelay() {
        val target = ActiveChallengeState(
            changeType = ChangeType.REMOVE_MINDFUL_APP,
            targetId = "com.example.chat",
            targetName = "Chat",
            description = "remove Chat from Mindful Tracking"
        )
        val state = MindfulAppsUiState(
            challengeType = ChallengeType.TYPING,
            activeChallenge = target,
            pendingRemovePackages = setOf("com.example.chat")
        )

        assertEquals(ChallengeType.DELAY, state.activeChallengeType)
        assertEquals(ChallengeType.TYPING, state.copy(pendingRemovePackages = emptySet()).activeChallengeType)
    }
}
