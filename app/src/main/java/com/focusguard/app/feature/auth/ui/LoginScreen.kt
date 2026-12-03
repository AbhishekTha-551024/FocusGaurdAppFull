package com.focusguard.app.feature.auth.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.auth.ui.components.AuthErrorBanner
import com.focusguard.app.feature.auth.ui.components.LoginFeatureRow
import com.focusguard.app.feature.auth.ui.components.resolveAuthMessage

// Google Sign-In button identity colors mandated by Google branding guidelines.
private val GoogleGBlue = Color(0xFF4285F4)
private val GoogleButtonBg = Color(0xFFF7F8FA)
private val GoogleButtonText = Color(0xFF1F2329)
private val GoogleButtonBorder = Color(0xFFDADCE0)

/**
 * Mandatory Google Sign-In screen shown before accessing the main application UI.
 * Background protection services, overlays, and Deep Focus never depend on this gate.
 */
@Composable
fun LoginScreen(
    authState: AuthUiState,
    onSignInWithGoogle: () -> Unit,
    onAddGoogleAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    val radii = FocusTheme.radii
    val sizes = FocusTheme.sizes
    val feedback = LocalFocusFeedback.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()

    val shieldScale = if (reducedMotion) {
        1f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "shield_pulse")
        val animated by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(FocusMotion.BREATH_HALF_CYCLE_MS, easing = FocusMotion.EaseOutQuint),
                repeatMode = RepeatMode.Reverse
            ),
            label = "shield_scale"
        )
        animated
    }

    val bannerMessage = resolveAuthMessage(authState)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(c.background, c.surface1.copy(alpha = 0.7f), c.background)
                )
            )
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = sp.xxl, vertical = sp.xxl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.rowTwoLine)
                    .scale(shieldScale)
                    .clip(CircleShape)
                    .background(c.accentSoft)
                    .border(sizes.borderMedium, c.accentBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Shield),
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(sizes.iconLg)
                )
            }

            Spacer(modifier = Modifier.height(sp.xl))

            Surface(
                shape = RoundedCornerShape(radii.pill),
                color = c.accentSoft,
                border = BorderStroke(sizes.borderHairline, c.accentBorder)
            ) {
                Text(
                    text = stringResource(R.string.auth_badge_brand),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent,
                    modifier = Modifier.padding(horizontal = sp.md, vertical = sp.xxs)
                )
            }

            Spacer(modifier = Modifier.height(sp.lg))

            Text(
                text = stringResource(R.string.auth_welcome_title),
                style = MaterialTheme.typography.headlineLarge,
                color = c.textPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(sp.md))

            Text(
                text = stringResource(R.string.auth_welcome_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(sp.xxl))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(radii.card))
                    .background(c.surface1)
                    .border(sizes.borderHairline, c.borderSubtle, RoundedCornerShape(radii.card))
                    .padding(horizontal = sp.xl, vertical = sp.lg),
                verticalArrangement = Arrangement.spacedBy(sp.md)
            ) {
                LoginFeatureRow(text = stringResource(R.string.auth_feature_block))
                LoginFeatureRow(text = stringResource(R.string.auth_feature_limits))
                LoginFeatureRow(text = stringResource(R.string.auth_feature_partner))
                LoginFeatureRow(text = stringResource(R.string.auth_feature_uninstall))
            }

            Spacer(modifier = Modifier.height(sp.xxl))

            AnimatedVisibility(
                visible = bannerMessage != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                if (bannerMessage != null) {
                    AuthErrorBanner(
                        message = bannerMessage,
                        isLoading = authState.isLoading,
                        showAddAccount = authState.canAddGoogleAccount,
                        onRetry = {
                            feedback?.onPresetSnap(view)
                            onSignInWithGoogle()
                        },
                        onAddAccount = {
                            feedback?.onPresetSnap(view)
                            onAddGoogleAccount()
                        }
                    )
                }
            }

            if (bannerMessage != null) {
                Spacer(modifier = Modifier.height(sp.md))
            }

            Button(
                onClick = {
                    if (!authState.isLoading) {
                        feedback?.onPresetSnap(view)
                        onSignInWithGoogle()
                    }
                },
                enabled = !authState.isLoading,
                shape = RoundedCornerShape(radii.tile),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoogleButtonBg,
                    contentColor = GoogleButtonText,
                    disabledContainerColor = GoogleButtonBg.copy(alpha = 0.72f),
                    disabledContentColor = GoogleButtonText.copy(alpha = 0.72f)
                ),
                border = BorderStroke(sizes.borderHairline, GoogleButtonBorder),
                contentPadding = PaddingValues(horizontal = sp.lg, vertical = sp.md),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.rowCompact)
            ) {
                if (authState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(sizes.iconMd),
                        strokeWidth = sizes.borderMedium,
                        color = GoogleGBlue
                    )
                    Spacer(modifier = Modifier.width(sp.md))
                    Text(
                        text = stringResource(R.string.auth_signing_in),
                        style = MaterialTheme.typography.labelLarge,
                        color = GoogleButtonText
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconLg)
                            .clip(CircleShape)
                            .background(GoogleButtonBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "G",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                            color = GoogleGBlue
                        )
                    }
                    Spacer(modifier = Modifier.width(sp.md))
                    Text(
                        text = stringResource(R.string.auth_continue_with_google),
                        style = MaterialTheme.typography.labelLarge,
                        color = GoogleButtonText
                    )
                }
            }

            Spacer(modifier = Modifier.height(sp.xl))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Lock),
                    contentDescription = null,
                    tint = c.textMuted,
                    modifier = Modifier.size(sizes.iconSm)
                )
                Text(
                    text = stringResource(R.string.auth_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
