package com.focusguard.app.feature.settings.ui

import android.content.Context
import com.focusguard.app.R
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.feature.settings.domain.ChallengeApplyResult
import com.focusguard.app.feature.settings.domain.SettingsFeedUseCase
import com.focusguard.app.feature.settings.application.SettingsOverlayUseCase
import com.focusguard.app.feature.settings.domain.SettingsProtectionUseCase

object SettingsChallengeHandler {

    suspend fun resolveChallengeSuccess(
        challenge: ActiveChallengeState,
        context: Context,
        feedUseCase: SettingsFeedUseCase,
        overlayUseCase: SettingsOverlayUseCase,
        protectionUseCase: SettingsProtectionUseCase
    ): ChallengeApplyResult {
        return when (challenge.changeType) {
            ChangeType.DISABLE_DISTRACTION_FEED -> {
                feedUseCase.disableFeed(challenge.targetId)
                ChallengeApplyResult.Applied
            }
            ChangeType.LOWER_COUNTDOWN -> {
                val targetSec = challenge.targetPayload?.toIntOrNull() ?: 5
                overlayUseCase.setBlockCountdownSeconds(targetSec)
                ChallengeApplyResult.Applied
            }
            else -> protectionUseCase.handleChallengeSuccess(challenge, context)
        }
    }

    fun createRevokePartnerChallenge(
        partnershipId: String,
        remainingDays: Long,
        context: Context? = null
    ): ActiveChallengeState {
        val desc = if (remainingDays > 0) {
            "revoke your Accountability Partner (${formatRemainingDays(remainingDays, context)} in timed lock) and disable protection"
        } else {
            "revoke your Accountability Partner and disable protection"
        }
        return ActiveChallengeState(
            changeType = ChangeType.CHANGE_CHALLENGE_TYPE,
            targetId = partnershipId,
            targetName = "Accountability Partner",
            targetPayload = "REVOKE_PARTNER",
            description = desc
        )
    }

    fun createUninstallChallenge(remainingDays: Long, context: Context? = null): ActiveChallengeState {
        val desc = if (remainingDays > 0) {
            "turn off protection (${formatRemainingDays(remainingDays, context)}) and permanently uninstall FocusGuard"
        } else {
            "turn off protection and permanently uninstall FocusGuard"
        }
        return ActiveChallengeState(
            changeType = ChangeType.UNINSTALL_REQUEST,
            targetId = "uninstall_app",
            targetName = "Uninstall FocusGuard",
            targetPayload = "LAUNCH_UNINSTALL",
            description = desc
        )
    }

    fun createTurnOffProtectionChallenge(remainingDays: Long, context: Context? = null): ActiveChallengeState {
        val desc = if (remainingDays > 0) {
            "turn off Uninstall Protection (${formatRemainingDays(remainingDays, context)} in timed lock)"
        } else {
            "turn off Uninstall Protection"
        }
        return ActiveChallengeState(
            changeType = ChangeType.UNINSTALL_REQUEST,
            targetId = "uninstall_protection",
            targetName = "Uninstall Protection",
            targetPayload = "false",
            description = desc
        )
    }

    fun createLowerCountdownChallenge(currentSeconds: Int, targetSeconds: Int): ActiveChallengeState {
        return ActiveChallengeState(
            changeType = ChangeType.LOWER_COUNTDOWN,
            targetId = "countdown_seconds",
            targetName = "Overlay Countdown",
            targetPayload = targetSeconds.toString(),
            description = "decrease block screen countdown from ${currentSeconds}s to ${targetSeconds}s"
        )
    }

    fun createRemoveChallengeState(remainingDays: Long, context: Context? = null): ActiveChallengeState {
        val lockStatus = if (remainingDays > 0) {
            " Uninstall Protection remains active with ${formatRemainingDays(remainingDays, context)}."
        } else {
            " Uninstall Protection and Device Admin remain unchanged."
        }
        return ActiveChallengeState(
            changeType = ChangeType.CHANGE_CHALLENGE_TYPE,
            targetId = "remove_challenge",
            targetName = "Accountability Challenge",
            targetPayload = "REMOVE_CHALLENGE",
            description = "Remove the Friction challenge only.$lockStatus"
        )
    }

    private fun formatRemainingDays(remainingDays: Long, context: Context?): String {
        val days = remainingDays.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return context?.resources?.getQuantityString(R.plurals.timed_lock_days_remaining, days, days)
            ?: if (days == 1) "$days day remaining" else "$days days remaining"
    }

    fun createChangeChallengeState(type: ChallengeType, sentence: String, delayHours: Int): ActiveChallengeState {
        val payload = "${type.name}|$sentence|$delayHours"
        return ActiveChallengeState(
            changeType = ChangeType.CHANGE_CHALLENGE_TYPE,
            targetId = "challenge_type",
            targetName = "Accountability Challenge",
            targetPayload = payload,
            description = "change accountability challenge to ${type.name}"
        )
    }

    fun createPendingChangeChallengeState(): ActiveChallengeState {
        return ActiveChallengeState(
            changeType = ChangeType.CHANGE_CHALLENGE_TYPE,
            targetId = "challenge_type",
            targetName = "Accountability Challenge",
            description = "modify accountability challenge settings"
        )
    }

    fun createPendingLowerCountdownState(): ActiveChallengeState {
        return ActiveChallengeState(
            changeType = ChangeType.LOWER_COUNTDOWN,
            targetId = "countdown_seconds",
            targetName = "Overlay Countdown",
            description = "decrease block screen countdown"
        )
    }
}
