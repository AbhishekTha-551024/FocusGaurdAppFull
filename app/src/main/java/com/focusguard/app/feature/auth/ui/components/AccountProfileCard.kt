package com.focusguard.app.feature.auth.ui.components

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.AuthUser

@Composable
fun AccountProfileCard(
    user: AuthUser?,
    isLoading: Boolean,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    isSignOutLocked: Boolean = false,
    signOutLockReason: String? = null
) {
    val c = FocusTheme.colors
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var showSignOutLockedDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = c.surface1),
            border = androidx.compose.foundation.BorderStroke(
                1.2.dp,
                if (user != null) c.success.copy(alpha = 0.35f) else c.accentBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 14.dp, start = 16.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (user == null) {
                    AccountLoggedOutSection(
                        isLoading = isLoading,
                        onSignInWithGoogle = onSignInWithGoogle
                    )
                } else {
                    // ── Logged In State ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(c.accent, c.success)
                                        )
                                    )
                                    .border(1.5.dp, c.success.copy(alpha = 0.6f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = user.displayInitial,
                                    color = c.onAccent,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = user.displayName ?: "Google User",
                                        color = c.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Verified",
                                        tint = c.success,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = user.email ?: "Account Connected",
                                    color = c.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Sign Out Button
                        OutlinedButton(
                            onClick = {
                                if (isSignOutLocked) {
                                    showSignOutLockedDialog = true
                                } else {
                                    showSignOutConfirmDialog = true
                                }
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = c.danger
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, c.danger.copy(alpha = 0.4f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = c.danger
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Sign Out",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.danger
                            )
                        }
                    }

                    // Cloud Protection Status Sub-bar
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSignOutLocked) c.dangerSoft else c.accentSoft,
                        border = androidx.compose.foundation.BorderStroke(
                            0.8.dp,
                            if (isSignOutLocked) c.danger.copy(alpha = 0.35f) else c.success.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isSignOutLocked) Icons.Default.Lock else Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = if (isSignOutLocked) c.danger else c.success,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isSignOutLocked) "Sign out locked · Uninstall Protection active" else "Account synced · Protection active & secured",
                                color = if (isSignOutLocked) c.danger else c.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Top Badge
        Surface(
            shape = RoundedCornerShape(topStart = 10.dp, topEnd = 4.dp, bottomEnd = 10.dp, bottomStart = 4.dp),
            color = if (user != null) c.accentSoft else c.surface2,
            shadowElevation = 3.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, c.borderSubtle),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 14.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (user != null) Icons.Default.CheckCircle else Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (user != null) c.accent else c.textSecondary,
                    modifier = Modifier.size(10.dp)
                )
                Text(
                    text = if (user != null) "Google Account Connected" else "Account & Cloud Sync",
                    color = if (user != null) c.accent else c.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.2.sp
                )
            }
        }
    }

    // Sign Out Confirmation Dialog
    AccountSignOutConfirmDialog(
        show = showSignOutConfirmDialog,
        onConfirm = {
            showSignOutConfirmDialog = false
            onSignOut()
        },
        onDismiss = { showSignOutConfirmDialog = false }
    )

    // Sign Out Locked Explanation Dialog
    AccountSignOutLockedDialog(
        show = showSignOutLockedDialog,
        reason = signOutLockReason,
        onDismiss = { showSignOutLockedDialog = false }
    )
}
