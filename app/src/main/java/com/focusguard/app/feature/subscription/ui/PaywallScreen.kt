package com.focusguard.app.feature.subscription.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.ProPalette
import com.focusguard.app.feature.subscription.data.BillingError
import com.focusguard.app.feature.subscription.domain.PurchaseStatus
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan

/** Screen 2 of the Pro flow: live Google Play plans + slide-to-buy checkout. */
@Composable
fun PaywallScreen(
    viewModel: PaywallViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    LaunchedEffect(Unit) { viewModel.onCheckoutShown() }

    PaywallContent(
        uiState = uiState,
        onSelectPlan = viewModel::selectPlan,
        onPurchase = { viewModel.purchaseSelectedPlan(activity) },
        onRetry = viewModel::retry,
        onRestore = viewModel::restorePurchases,
        onClose = onClose,
        modifier = modifier
    )
}

@Composable
internal fun PaywallContent(
    uiState: PaywallUiState,
    onSelectPlan: (SubscriptionPlan) -> Unit,
    onPurchase: () -> Unit,
    onRetry: () -> Unit,
    onRestore: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize().background(ProPalette.canvas).safeDrawingPadding()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = if (uiState.isPro) 24.dp else 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProTopBar(onClose = onClose)
            LaurelCrest()
            Text(
                text = stringResource(if (uiState.isPro) R.string.paywall_pro_active_title else R.string.pro_headline),
                color = ProPalette.textPrimary,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            if (uiState.isPro) {
                ProActiveContent(onDone = onClose)
                return@Column
            }
            PlansSection(uiState, onSelectPlan, onRetry)
            if (uiState.purchaseStatus == PurchaseStatus.PENDING) {
                InfoBanner(stringResource(R.string.paywall_pending), ProPalette.gold)
            }
            if (uiState.error != null && !uiState.showPlansError) {
                InfoBanner(billingErrorText(uiState.error), ProPalette.coral)
            }
            Text(
                stringResource(R.string.paywall_highlights_title),
                color = ProPalette.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                item { HighlightCard(stringResource(R.string.paywall_highlight_1_title), stringResource(R.string.paywall_highlight_1_body)) }
                item { HighlightCard(stringResource(R.string.paywall_highlight_2_title), stringResource(R.string.paywall_highlight_2_body)) }
                item { HighlightCard(stringResource(R.string.paywall_highlight_3_title), stringResource(R.string.paywall_highlight_3_body)) }
            }
            TextButton(onClick = onRestore, enabled = uiState.purchaseStatus != PurchaseStatus.PURCHASING) {
                Text(stringResource(R.string.paywall_restore_purchase), color = ProPalette.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(stringResource(R.string.paywall_cancel_anytime), color = ProPalette.textMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
        }

        if (!uiState.isPro) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, ProPalette.canvas, ProPalette.canvas)))
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                SlideToBuyButton(
                    label = stringResource(R.string.paywall_slide_label),
                    accessibilityLabel = stringResource(R.string.paywall_slide_a11y),
                    enabled = uiState.canPurchase,
                    onConfirmed = onPurchase
                )
            }
        }
    }
}

@Composable
private fun PlansSection(uiState: PaywallUiState, onSelectPlan: (SubscriptionPlan) -> Unit, onRetry: () -> Unit) {
    when {
        uiState.isLoadingPlans -> Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(color = ProPalette.coral, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.paywall_loading_plans), color = ProPalette.textSecondary, fontSize = 14.sp)
        }
        uiState.showPlansError -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ProPalette.cardBorder, RoundedCornerShape(18.dp))
                .background(ProPalette.card, RoundedCornerShape(18.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.paywall_plans_error_title), color = ProPalette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(billingErrorText(uiState.error ?: BillingError.UNKNOWN), color = ProPalette.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = ProPalette.coral, contentColor = ProPalette.onCoral),
                shape = RoundedCornerShape(50),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(stringResource(R.string.paywall_retry), fontWeight = FontWeight.Bold) }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            uiState.plans.forEach { option ->
                PlanCard(option = option, selected = option.plan == uiState.selectedPlan, onClick = { onSelectPlan(option.plan) })
            }
        }
    }
}

@Composable
private fun ProActiveContent(onDone: () -> Unit) {
    Text(stringResource(R.string.paywall_pro_active_body), color = ProPalette.textSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
    Button(
        onClick = onDone,
        colors = ButtonDefaults.buttonColors(containerColor = ProPalette.coral, contentColor = ProPalette.onCoral),
        shape = RoundedCornerShape(50),
        modifier = Modifier.fillMaxWidth().height(54.dp)
    ) { Text(stringResource(R.string.paywall_done), fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

@Composable
private fun InfoBanner(text: String, accent: Color) {
    Text(
        text = text,
        color = ProPalette.textPrimary,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    )
}

@Composable
internal fun billingErrorText(error: BillingError): String = stringResource(
    when (error) {
        BillingError.NOT_READY -> R.string.billing_error_not_ready
        BillingError.NETWORK -> R.string.billing_error_network
        BillingError.BILLING_UNAVAILABLE -> R.string.billing_error_unavailable
        BillingError.PRODUCTS_UNAVAILABLE -> R.string.billing_error_products
        BillingError.NO_ACTIVE_SUBSCRIPTION -> R.string.billing_error_no_active
        BillingError.ACKNOWLEDGE_FAILED -> R.string.billing_error_ack
        BillingError.UNKNOWN -> R.string.billing_error_unknown
    }
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
