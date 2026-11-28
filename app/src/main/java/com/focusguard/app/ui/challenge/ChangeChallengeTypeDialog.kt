package com.focusguard.app.ui.challenge

import com.focusguard.app.core.designsystem.theme.FocusTheme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.database.entity.PartnershipEntity
import com.focusguard.app.core.model.PartnershipStatus

@Composable
fun ChangeChallengeTypeDialog(
    currentType: ChallengeType,
    currentSentence: String,
    currentDelayHours: Int = 0,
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
    var selectedType by remember {
        mutableStateOf(if (currentType == ChallengeType.PARTNER && !isUserLoggedIn) ChallengeType.TYPING else currentType)
    }
    var sentence by remember {
        mutableStateOf(
            if (currentSentence.trim().length >= 500) currentSentence.trim()
            else CommitmentChallengeGenerator.generate()
        )
    }
    var delayHours by remember { mutableIntStateOf(currentDelayHours) }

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

                // ── Option 1: Self-Commitment Mode (Typing Challenge · 100% Offline) ──
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectedType == ChallengeType.TYPING) c.accentSoft else c.surface2,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (selectedType == ChallengeType.TYPING) c.accent else c.borderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedType = ChallengeType.TYPING }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(
                                selected = selectedType == ChallengeType.TYPING,
                                onClick = { selectedType = ChallengeType.TYPING },
                                colors = RadioButtonDefaults.colors(selectedColor = c.accent)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Self-Commitment Mode",
                                        color = c.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = c.accentSoft
                                    ) {
                                        Text(
                                            text = "100% Offline",
                                            color = c.accent,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "Requires typing a random 500+ character text with complex symbols [-, ;, ', etc.] to prevent impulse bypass.",
                            color = c.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.padding(start = 44.dp)
                        )
                    }
                }

                // ── Option 2: True Hard Mode (Accountability Partner Gated) ──
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectedType == ChallengeType.PARTNER) c.warningSoft else c.surface2,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (selectedType == ChallengeType.PARTNER) c.warning else c.borderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (isUserLoggedIn) {
                                selectedType = ChallengeType.PARTNER
                            } else {
                                onSignInWithGoogle()
                            }
                        }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(
                                selected = selectedType == ChallengeType.PARTNER,
                                onClick = {
                                    if (isUserLoggedIn) {
                                        selectedType = ChallengeType.PARTNER
                                    } else {
                                        onSignInWithGoogle()
                                    }
                                },
                                enabled = isUserLoggedIn,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = c.warning,
                                    unselectedColor = if (isUserLoggedIn) c.textSecondary else c.textDisabled
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Accountability Partner",
                                        color = if (isUserLoggedIn) c.textPrimary else c.textSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (!isUserLoggedIn) c.dangerSoft else c.warningSoft
                                    ) {
                                        Text(
                                            text = if (!isUserLoggedIn) "Login Required" else "True Hard Mode",
                                            color = if (!isUserLoggedIn) c.danger else c.warning,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Action Buttons (Cancel / Confirm) ──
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
                        ChallengeType.PARTNER -> hasPartner
                    }
                    var isSubmitting by remember { mutableStateOf(false) }

                    Button(
                        onClick = {
                            if (!isSubmitting) {
                                isSubmitting = true
                                val finalSentence = if (sentence.trim().length >= 500) sentence.trim() else CommitmentChallengeGenerator.generate()
                                onConfirmChange(selectedType, finalSentence, delayHours)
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
