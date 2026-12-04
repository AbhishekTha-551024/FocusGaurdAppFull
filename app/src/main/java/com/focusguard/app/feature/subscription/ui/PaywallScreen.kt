package com.focusguard.app.feature.subscription.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusObsidianColors
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.designsystem.theme.LocalFocusColors
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan

@Composable
fun PaywallScreen(
    viewModel: PaywallViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()

    PaywallContent(
        uiState = uiState,
        onSelectPlan = viewModel::selectPlan,
        onContinueClick = {
            if (uiState.isPro) onClose() else viewModel.purchaseSelectedPlan(activity)
        },
        onRestoreClick = viewModel::restorePurchases,
        onDismissError = viewModel::dismissError,
        onDebugOverride = viewModel::setDebugProOverride,
        onClose = onClose,
        modifier = modifier
    )
}

@Composable
internal fun PaywallContent(
    uiState: PaywallUiState,
    onSelectPlan: (SubscriptionPlan) -> Unit,
    onContinueClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onDismissError: () -> Unit,
    onDebugOverride: (Boolean?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalFocusColors provides FocusObsidianColors) {
        val c = FocusTheme.colors
        val r = FocusTheme.radii
        val sp = FocusTheme.spacing

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(c.background, c.surface1, c.background)))
                .safeDrawingPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = sp.lg, vertical = sp.md),
                verticalArrangement = Arrangement.spacedBy(sp.lg)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(r.pill),
                        color = c.accentSoft,
                        border = BorderStroke(1.dp, c.accentBorder)
                    ) {
                        Text(
                            text = stringResource(R.string.paywall_badge),
                            color = c.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            painter = painterResource(id = FgIcons.Close),
                            contentDescription = stringResource(R.string.common_dismiss),
                            tint = c.textSecondary
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                    Text(
                        text = if (uiState.isPro) stringResource(R.string.paywall_pro_unlocked_title)
                        else stringResource(R.string.paywall_title),
                        color = c.textPrimary,
                        fontSize = 28.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.paywall_subtitle),
                        color = c.textSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                    PaywallBenefitRow(FgIcons.Wallpaper, stringResource(R.string.paywall_benefit_overlay_title), stringResource(R.string.paywall_benefit_overlay_desc))
                    PaywallBenefitRow(FgIcons.BookmarkFilled, stringResource(R.string.paywall_benefit_quotes_title), stringResource(R.string.paywall_benefit_quotes_desc))
                    PaywallBenefitRow(FgIcons.Lock, stringResource(R.string.paywall_benefit_lock_title), stringResource(R.string.paywall_benefit_lock_desc))
                }

                Column(verticalArrangement = Arrangement.spacedBy(sp.md)) {
                    uiState.plans.forEach { option ->
                        PaywallPlanCard(
                            option = option,
                            selected = uiState.selectedPlan == option.plan,
                            onClick = { onSelectPlan(option.plan) }
                        )
                    }
                }

                if (!uiState.errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(r.tile),
                        color = c.dangerSoft,
                        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = uiState.errorMessage, color = c.danger, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = onDismissError, modifier = Modifier.size(28.dp)) {
                                Icon(painter = painterResource(id = FgIcons.Close), contentDescription = stringResource(R.string.common_dismiss), tint = c.danger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Button(
                    onClick = onContinueClick,
                    enabled = !uiState.isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(r.tile),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = c.onAccent)
                    } else {
                        Text(
                            text = when {
                                uiState.isPro -> stringResource(R.string.paywall_pro_unlocked_cta)
                                uiState.hasSelectedFreeTrial -> stringResource(R.string.paywall_cta_start_trial)
                                else -> stringResource(R.string.paywall_cta_continue)
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                TextButton(
                    onClick = onRestoreClick,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(text = stringResource(R.string.paywall_restore_purchase), color = c.textSecondary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }

                if (uiState.isDebugBuild) {
                    DebugOverrideBar(currentOverride = uiState.debugProOverride, onSelectOverride = onDebugOverride)
                }

                Text(
                    text = stringResource(R.string.paywall_legal_note),
                    color = c.textMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                    modifier = Modifier.fillMaxWidth().padding(bottom = sp.md)
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
