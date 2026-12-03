package com.focusguard.app.feature.auth.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.policy.AuthGateMessage
import com.focusguard.app.feature.auth.ui.AuthErrorKind
import com.focusguard.app.feature.auth.ui.AuthUiState

@Composable
internal fun AuthErrorBanner(
    message: String,
    isLoading: Boolean,
    showAddAccount: Boolean,
    onRetry: () -> Unit,
    onAddAccount: () -> Unit
) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    val radii = FocusTheme.radii
    val sizes = FocusTheme.sizes

    Surface(
        shape = RoundedCornerShape(radii.tile),
        color = c.dangerSoft,
        border = BorderStroke(sizes.borderHairline, c.danger.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Warning),
                    contentDescription = null,
                    tint = c.danger,
                    modifier = Modifier
                        .padding(top = sp.xxs)
                        .size(sizes.iconSm)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.danger,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(sp.sm, Alignment.End)
            ) {
                if (showAddAccount) {
                    OutlinedButton(
                        onClick = onAddAccount,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(radii.sm),
                        border = BorderStroke(sizes.borderHairline, c.accentBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.accent),
                        contentPadding = PaddingValues(horizontal = sp.md, vertical = sp.xxs),
                        modifier = Modifier.heightIn(min = sizes.touchTargetMin)
                    ) {
                        Text(
                            text = stringResource(R.string.auth_add_google_account),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRetry,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(radii.sm),
                    border = BorderStroke(sizes.borderHairline, c.danger.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.danger),
                    contentPadding = PaddingValues(horizontal = sp.md, vertical = sp.xxs),
                    modifier = Modifier.heightIn(min = sizes.touchTargetMin)
                ) {
                    Text(
                        text = stringResource(R.string.auth_retry),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
internal fun resolveAuthMessage(authState: AuthUiState): String? {
    if (authState.errorKind != null) {
        return when (authState.errorKind) {
            AuthErrorKind.CANCELLED -> stringResource(R.string.auth_error_cancelled)
            AuthErrorKind.NO_ACCOUNT -> stringResource(R.string.auth_error_no_account)
            AuthErrorKind.NETWORK -> stringResource(R.string.auth_error_network)
            AuthErrorKind.REVOKED_OR_DISABLED -> stringResource(R.string.auth_error_revoked)
            AuthErrorKind.INVALID_CREDENTIAL -> stringResource(R.string.auth_error_invalid_credential)
            AuthErrorKind.CONFIG_ERROR -> stringResource(R.string.auth_error_config)
            AuthErrorKind.SIGN_OUT_LOCKED -> authState.errorMessage ?: stringResource(R.string.auth_error_unknown)
            AuthErrorKind.UNKNOWN -> stringResource(R.string.auth_error_unknown)
        }
    }
    return when (authState.gateMessage) {
        AuthGateMessage.SESSION_REVOKED_OR_DISABLED -> stringResource(R.string.auth_error_revoked)
        null -> null
    }
}

@Composable
internal fun LoginFeatureRow(text: String) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sp.md)
    ) {
        Box(
            modifier = Modifier
                .size(sp.sm)
                .clip(CircleShape)
                .background(c.accent)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textPrimary
        )
    }
}
