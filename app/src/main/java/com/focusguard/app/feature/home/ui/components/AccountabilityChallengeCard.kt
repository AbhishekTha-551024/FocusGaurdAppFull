package com.focusguard.app.feature.home.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.database.entity.PartnershipEntity
import com.focusguard.app.core.designsystem.theme.*
import com.focusguard.app.core.model.PartnershipStatus

/** Home Dashboard card displaying active Accountability Challenge (typing, delay, or partner lock). */
@Composable
fun AccountabilityChallengeCard(
    isChallengeActive: Boolean,
    challengeType: ChallengeType,
    partnership: PartnershipEntity?,
    onRequestRemoveChallenge: () -> Unit,
    onOpenAddChallengeDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Box(modifier = modifier.fillMaxWidth()) {
        if (isChallengeActive) {
            val isPartnerTier = challengeType == ChallengeType.PARTNER
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = c.surface1),
                border = androidx.compose.foundation.BorderStroke(
                    1.2.dp,
                    c.success.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 15.dp, bottom = 10.dp, start = 12.dp, end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPartnerTier) "True Hard Mode" else "Self-Commitment Mode",
                                color = c.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isPartnerTier) c.warning else c.success)
                                )
                                Text(
                                    text = if (isPartnerTier) {
                                        val pEmail = partnership?.partnerEmail
                                        if (pEmail != null) "Active · Partner ($pEmail)" else "Active · Partner Approval Required"
                                    } else {
                                        "Active · Typing barrier on (Offline)"
                                    },
                                    color = if (isPartnerTier) c.warning else c.success,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onRequestRemoveChallenge,
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, c.danger.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = c.dangerSoft),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = c.danger,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Remove", color = c.danger, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (isPartnerTier) {
                        val partnerEmail = partnership?.partnerEmail ?: "No partner linked"
                        val isPending = partnership?.status == PartnershipStatus.PENDING_INVITE
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = c.warningSoft,
                            border = androidx.compose.foundation.BorderStroke(0.8.dp, c.warning.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SupervisorAccount,
                                    contentDescription = null,
                                    tint = c.warning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Partner: $partnerEmail",
                                        color = c.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                    Text(
                                        text = if (isPending) "Invite pending · Awaiting partner acceptance" else "Approval from this partner is required to unblock or modify focus rules",
                                        color = c.textSecondary,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Top-Left Badge (Active)
            Surface(
                shape = RoundedCornerShape(topStart = 10.dp, topEnd = 4.dp, bottomEnd = 10.dp, bottomStart = 4.dp),
                color = if (isPartnerTier) c.warningSoft else c.accentSoft,
                shadowElevation = 3.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, if (isPartnerTier) c.warning.copy(alpha = 0.5f) else c.accentBorder),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isPartnerTier) Icons.Default.SupervisorAccount else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (isPartnerTier) c.warning else c.accent,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = if (isPartnerTier) "PARTNER GATED (HARD MODE)" else "FRICTION ON",
                        color = if (isPartnerTier) c.warning else c.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.2.sp
                    )
                }
            }
        } else {
            // INACTIVE STATE: Show "Add Accountability" Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = c.surface1),
                border = androidx.compose.foundation.BorderStroke(
                    1.2.dp,
                    c.warning.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clickable { onOpenAddChallengeDialog() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 14.dp, start = 14.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(c.warningSoft)
                            .border(1.dp, c.warning.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = c.warning,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Accountability Challenge",
                            color = c.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "No friction active. Add a barrier to keep your promises.",
                            color = c.textSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp
                        )
                    }

                    Button(
                        onClick = onOpenAddChallengeDialog,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = c.onAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            // Top-Left Badge (Inactive)
            Surface(
                shape = RoundedCornerShape(topStart = 10.dp, topEnd = 4.dp, bottomEnd = 10.dp, bottomStart = 4.dp),
                color = c.warningSoft,
                shadowElevation = 3.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, c.warning.copy(alpha = 0.4f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = null,
                        tint = c.warning,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "FRICTION OFF",
                        color = c.warning,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp
                    )
                }
            }
        }
    }
}
