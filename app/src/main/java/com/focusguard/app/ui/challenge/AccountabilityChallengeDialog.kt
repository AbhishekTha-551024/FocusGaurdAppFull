package com.focusguard.app.ui.challenge

import androidx.compose.runtime.Composable
import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.ChallengeType

@Composable
fun AccountabilityChallengeDialog(
    challenge: ActiveChallengeState,
    challengeType: ChallengeType,
    commitmentSentence: String,
    partnerEmail: String? = null,
    partnerStatusMessage: String? = null,
    onTypingConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    when (challengeType) {
        ChallengeType.PARTNER -> {
            if (partnerStatusMessage != null) {
                PartnerApprovalPendingDialog(
                    actionDescription = challenge.description,
                    partnerEmail = partnerEmail,
                    statusMessage = partnerStatusMessage,
                    onDismiss = onCancel
                )
            } else {
                PartnerApprovalPendingDialog(
                    actionDescription = challenge.description,
                    partnerEmail = partnerEmail,
                    onDismiss = onCancel
                )
            }
        }
        ChallengeType.DELAY -> {
            DelayChallengeDialog(
                challenge = challenge,
                onDismiss = onCancel
            )
        }
        ChallengeType.TYPING -> {
            SentenceTypingChallengeDialog(
                actionDescription = challenge.description,
                targetSentence = commitmentSentence,
                onConfirm = onTypingConfirm,
                onCancel = onCancel
            )
        }
    }
}
