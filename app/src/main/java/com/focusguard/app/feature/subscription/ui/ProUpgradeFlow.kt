package com.focusguard.app.feature.subscription.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

private enum class ProStep { BENEFITS, CHECKOUT }

/**
 * Two-step Pro flow: [ProBenefitsScreen] -> [PaywallScreen]. Back from checkout returns to benefits;
 * back from benefits closes the flow.
 */
@Composable
fun ProUpgradeFlow(
    viewModel: PaywallViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by rememberSaveable { mutableStateOf(ProStep.BENEFITS) }
    BackHandler(enabled = step == ProStep.CHECKOUT) { step = ProStep.BENEFITS }

    AnimatedContent(
        targetState = step,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "pro_upgrade_step",
        modifier = modifier
    ) { current ->
        when (current) {
            ProStep.BENEFITS -> ProBenefitsScreen(
                onStartPro = { step = ProStep.CHECKOUT },
                onClose = onClose
            )
            ProStep.CHECKOUT -> PaywallScreen(
                viewModel = viewModel,
                onClose = onClose
            )
        }
    }
}
