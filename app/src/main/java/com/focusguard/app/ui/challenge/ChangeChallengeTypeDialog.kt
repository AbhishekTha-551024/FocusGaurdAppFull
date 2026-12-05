package com.focusguard.app.ui.challenge

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusguard.app.R
import com.focusguard.app.core.database.entity.PartnershipEntity
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.domain.policy.DelayChallengePolicy
import com.focusguard.app.domain.policy.ProFeatureGatePolicy
import com.focusguard.app.ui.pro.LocalProAccess

@Composable
fun ChangeChallengeTypeDialog(
    currentType: ChallengeType,
    currentSentence: String,
    currentDelayHours: Int = DelayChallengePolicy.DEFAULT_DELAY_HOURS,
    isUserLoggedIn: Boolean = false,
    currentUserEmail: String? = null,
    isAuthLoading: Boolean = false,
    partnership: PartnershipEntity? = null,
    isPartnerInviteLoading: Boolean = false,
    partnerInviteError: String? = null,
    title: String = "Select Accountability Challenge",
    confirmButtonText: String = "Activate Challenge",
    onSignInWithGoogle: () -> Unit = {},
    onSendPartnerInvite: (String) -> Unit = {},
    onConfirmChange: (ChallengeType, String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val pro = LocalProAccess.current
    // The globally stored type is authoritative for grandfathering; feature UiStates default to TYPING before loading.
    val storedType = pro.currentChallengeType ?: currentType
    fun isLocked(type: ChallengeType) = ProFeatureGatePolicy.requiresProForChallenge(pro.isPro, type, storedType)
    fun openUpgrade() { onDismiss(); pro.openUpgrade() }
    var selectedType by remember {
        val fallback = if (isLocked(ChallengeType.TYPING)) ChallengeType.DELAY else ChallengeType.TYPING
        mutableStateOf(if (currentType == ChallengeType.PARTNER && !isUserLoggedIn) fallback else currentType)
    }
    var sentence by remember {
        mutableStateOf(
            if (currentSentence.trim().length >= 500) currentSentence.trim()
            else CommitmentChallengeGenerator.generate()
        )
    }
    var delayHours by remember {
        mutableIntStateOf(
            if (currentDelayHours > 0) currentDelayHours else DelayChallengePolicy.DEFAULT_DELAY_HOURS
        )
    }

    val c = FocusTheme.colors
    val hasPartner = partnership != null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(1.5.dp, c.accentBorder, RoundedCornerShape(22.dp)),
            color = c.surface1
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = title,
                    color = c.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )

                ChallengeModeOptionCard(
                    selected = selectedType == ChallengeType.TYPING,
                    title = "Self-Commitment Mode",
                    badgeText = "100% Offline",
                    description = "Requires typing a random 500+ character text with complex symbols [-, ;, ', etc.] to prevent impulse bypass.",
                    accentColor = c.accent,
                    accentSoftColor = c.accentSoft,
                    proLocked = isLocked(ChallengeType.TYPING),
                    onClick = { if (isLocked(ChallengeType.TYPING)) openUpgrade() else selectedType = ChallengeType.TYPING }
                )

                ChallengeModeOptionCard(
                    selected = selectedType == ChallengeType.DELAY,
                    title = stringResource(R.string.challenge_picker_delay_title),
                    badgeText = stringResource(R.string.challenge_picker_delay_badge),
                    description = stringResource(R.string.challenge_picker_delay_desc),
                    accentColor = c.accent,
                    accentSoftColor = c.accentSoft,
                    onClick = { selectedType = ChallengeType.DELAY }
                )

                ChallengeModeOptionCard(
                    selected = selectedType == ChallengeType.PARTNER,
                    enabled = isUserLoggedIn,
                    title = "Accountability Partner",
                    badgeText = if (!isUserLoggedIn) "Login Required" else "True Hard Mode",
                    description = "Your linked Accountability Partner must approve before protections can be disabled.",
                    accentColor = c.warning,
                    accentSoftColor = c.warningSoft,
                    badgeTextColor = if (!isUserLoggedIn) c.danger else c.warning,
                    badgeBackgroundColor = if (!isUserLoggedIn) c.dangerSoft else c.warningSoft,
                    proLocked = isLocked(ChallengeType.PARTNER),
                    onClick = {
                        if (isLocked(ChallengeType.PARTNER)) {
                            openUpgrade()
                        } else if (isUserLoggedIn) {
                            selectedType = ChallengeType.PARTNER
                        } else {
                            onSignInWithGoogle()
                        }
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Cancel", color = c.textSecondary, fontSize = 12.5.sp)
                    }

                    val canConfirm = when (selectedType) {
                        ChallengeType.TYPING -> true
                        ChallengeType.DELAY -> true
                        ChallengeType.PARTNER -> hasPartner
                    }
                    var isSubmitting by remember { mutableStateOf(false) }

                    Button(
                        onClick = {
                            if (!isSubmitting) {
                                isSubmitting = true
                                val finalSentence = if (sentence.trim().length >= 500) {
                                    sentence.trim()
                                } else {
                                    CommitmentChallengeGenerator.generate()
                                }
                                val finalDelay = if (delayHours > 0) delayHours else DelayChallengePolicy.DEFAULT_DELAY_HOURS
                                onConfirmChange(selectedType, finalSentence, finalDelay)
                            }
                        },
                        enabled = canConfirm && !isSubmitting,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedType == ChallengeType.PARTNER) c.warning else c.accent,
                            contentColor = if (selectedType == ChallengeType.PARTNER) c.onWarning else c.onAccent
                        )
                    ) {
                        Text(
                            text = if (selectedType == ChallengeType.PARTNER && !hasPartner) "Link Partner First" else confirmButtonText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
