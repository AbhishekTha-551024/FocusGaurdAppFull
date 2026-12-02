package com.focusguard.app.feature.settings.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.AuthUser
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.feature.auth.ui.components.AccountSignOutConfirmDialog
import com.focusguard.app.feature.auth.ui.components.AccountSignOutLockedDialog
import com.focusguard.app.feature.settings.ui.SettingsUiState

@Composable
fun SettingsProfileHeroCard(
    user: AuthUser?,
    isAuthLoading: Boolean,
    uiState: SettingsUiState,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onOpenChallengeSettings: () -> Unit,
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var showSignOutLockedDialog by remember { mutableStateOf(false) }

    val challengeSubtitle = when {
        !uiState.isChallengeActive -> stringResource(R.string.settings_row_challenge_inactive)
        uiState.challengeType == ChallengeType.TYPING -> stringResource(R.string.settings_row_challenge_active_typing)
        uiState.challengeType == ChallengeType.DELAY -> stringResource(R.string.settings_row_challenge_active_delay)
        else -> stringResource(R.string.settings_row_challenge_active_partner)
    }
    val allGuardsReady = uiState.permissionStatus.isAccessibilityGranted

    SettingsGroupCard(modifier = modifier) {
        // 1. FocusGuard Profile Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (user != null) {
                            Brush.linearGradient(listOf(c.accent, c.success))
                        } else {
                            Brush.linearGradient(listOf(c.surface2, c.surface3))
                        }
                    )
                    .border(
                        width = 1.2.dp,
                        color = if (user != null) c.accentBorder else c.borderStrong,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (user != null) {
                    Text(
                        text = user.displayInitial,
                        color = c.onAccent,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        painter = painterResource(id = FgIcons.Shield),
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = user?.displayName ?: stringResource(R.string.settings_profile_local_title),
                        color = c.textPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (user != null) {
                        Icon(
                            painter = painterResource(id = FgIcons.CheckCircle),
                            contentDescription = stringResource(R.string.settings_profile_synced_status),
                            tint = c.success,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = user?.email ?: stringResource(R.string.settings_profile_local_subtitle),
                    color = c.textSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (user == null) {
                Button(
                    onClick = onSignInWithGoogle,
                    enabled = !isAuthLoading,
                    shape = RoundedCornerShape(FocusTheme.radii.pill),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                ) {
                    if (isAuthLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = c.onAccent)
                    } else {
                        Text(stringResource(R.string.settings_profile_sign_in), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        if (uiState.isSignOutLocked) {
                            showSignOutLockedDialog = true
                        } else {
                            showSignOutConfirmDialog = true
                        }
                    },
                    enabled = !isAuthLoading,
                    shape = RoundedCornerShape(FocusTheme.radii.pill),
                    border = BorderStroke(1.dp, if (uiState.isSignOutLocked) c.danger.copy(alpha = 0.45f) else c.borderStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                ) {
                    Text(
                        text = if (uiState.isSignOutLocked) stringResource(R.string.settings_profile_locked_badge) else stringResource(R.string.settings_profile_sign_out),
                        color = if (uiState.isSignOutLocked) c.danger else c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        SettingsGroupDivider()

        // 2. Accountability Barrier row
        SettingsActionRow(
            title = stringResource(R.string.settings_row_challenge_mode),
            subtitle = challengeSubtitle,
            leadingIcon = FgIcons.Lock,
            leadingTint = if (uiState.isChallengeActive) c.accent else c.warning,
            leadingBg = if (uiState.isChallengeActive) c.accentSoft else c.warningSoft,
            trailingValue = if (uiState.isChallengeActive) stringResource(R.string.settings_status_on) else stringResource(R.string.settings_status_off),
            isPendingRequested = uiState.isChangeChallengePending || uiState.isRemoveChallengePending,
            onClick = onOpenChallengeSettings
        )

        SettingsGroupDivider()

        // 3. Guard Services Readiness row
        SettingsActionRow(
            title = stringResource(R.string.settings_row_protection_readiness),
            subtitle = if (allGuardsReady) "Accessibility & Display Overlay active" else "Tap to refresh service permissions",
            leadingIcon = FgIcons.VerifiedUser,
            leadingTint = if (allGuardsReady) c.success else c.danger,
            leadingBg = if (allGuardsReady) c.successSoft else c.dangerSoft,
            trailingValue = if (allGuardsReady) stringResource(R.string.settings_status_ready) else stringResource(R.string.settings_status_needs_setup),
            onClick = onRefreshPermissions
        )
    }

    AccountSignOutConfirmDialog(
        show = showSignOutConfirmDialog,
        onConfirm = {
            showSignOutConfirmDialog = false
            onSignOut()
        },
        onDismiss = { showSignOutConfirmDialog = false }
    )

    AccountSignOutLockedDialog(
        show = showSignOutLockedDialog,
        reason = uiState.signOutLockReason,
        onDismiss = { showSignOutLockedDialog = false }
    )
}
