package com.focusguard.app.feature.subscription.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.ProPalette
import com.focusguard.app.feature.subscription.domain.PeriodUnit
import com.focusguard.app.feature.subscription.domain.PlanOption
import com.focusguard.app.feature.subscription.domain.SubscriptionPlan
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val MICROS_PER_UNIT = 1_000_000L
private const val LAUREL_LEAVES = 6

/** Top row shared by both Pro screens: gold `PRO` badge on the left, close/back on the right. */
@Composable
internal fun ProTopBar(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Image(painter = painterResource(R.drawable.ic_pro_crown), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.pro_badge), color = ProPalette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
        }
        IconButton(onClick = onClose) {
            Icon(painterResource(FgIcons.Close), contentDescription = stringResource(R.string.pro_close), tint = ProPalette.textSecondary)
        }
    }
}

/** Original laurel crest: two leaf arcs around the gold crown, with a label underneath. */
@Composable
internal fun LaurelCrest(modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(width = 132.dp, height = 84.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.height * 0.44f
                val center = Offset(size.width / 2f, size.height / 2f)
                val leaf = Size(size.height * 0.12f, size.height * 0.24f)
                for (i in 0 until LAUREL_LEAVES) {
                    // Screen angles (y down): 120° is lower-left, 245° is upper-left.
                    val angleDeg = 120f + i * 25f
                    val rad = angleDeg * PI.toFloat() / 180f
                    val dx = radius * cos(rad)
                    val dy = radius * sin(rad)
                    val color = ProPalette.gold.copy(alpha = 0.9f - i * 0.08f)
                    for (mirror in listOf(1f, -1f)) {
                        val pos = Offset(center.x + dx * mirror, center.y + dy)
                        rotate(degrees = angleDeg * mirror, pivot = pos) {
                            drawOval(color, topLeft = pos - Offset(leaf.width / 2, leaf.height / 2), size = leaf)
                        }
                    }
                }
            }
            Image(painter = painterResource(R.drawable.ic_pro_crown), contentDescription = null, modifier = Modifier.size(40.dp))
        }
        Text(stringResource(R.string.pro_crest_label), color = ProPalette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
    }
}

/** Formats Play micros in the Play currency for per-month equivalents (Play's own strings are used elsewhere). */
internal fun formatMicros(micros: Long, currencyCode: String, locale: Locale = Locale.getDefault()): String {
    val format = NumberFormat.getCurrencyInstance(locale)
    runCatching { Currency.getInstance(currencyCode) }.getOrNull()?.let { format.currency = it }
    return format.format(BigDecimal.valueOf(micros).divide(BigDecimal.valueOf(MICROS_PER_UNIT)))
}

@Composable
private fun trialLabel(option: PlanOption): String? = option.freeTrial?.let { trial ->
    when (trial.unit) {
        PeriodUnit.DAY -> stringResource(R.string.paywall_trial_days, trial.count)
        PeriodUnit.WEEK -> stringResource(R.string.paywall_trial_weeks, trial.count)
        PeriodUnit.MONTH -> stringResource(R.string.paywall_trial_months, trial.count)
        PeriodUnit.YEAR -> stringResource(R.string.paywall_trial_years, trial.count)
    }
}

@Composable
internal fun PlanCard(option: PlanOption, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val title = stringResource(
        when (option.plan) {
            SubscriptionPlan.YEARLY -> R.string.paywall_plan_yearly
            SubscriptionPlan.QUARTERLY -> R.string.paywall_plan_quarterly
            SubscriptionPlan.MONTHLY -> R.string.paywall_plan_monthly
        }
    )
    val badge = option.savePercent?.let { pct ->
        if (option.plan == SubscriptionPlan.YEARLY) stringResource(R.string.paywall_badge_best_value, pct)
        else stringResource(R.string.paywall_badge_save, pct)
    }
    val billed = when (option.plan) {
        SubscriptionPlan.YEARLY -> stringResource(R.string.paywall_billed_yearly, option.formattedPrice)
        SubscriptionPlan.QUARTERLY -> stringResource(R.string.paywall_billed_quarterly, option.formattedPrice)
        SubscriptionPlan.MONTHLY -> null
    }
    val perMonth = if (option.plan == SubscriptionPlan.MONTHLY) option.formattedPrice
    else formatMicros(option.perMonthMicros, option.priceCurrencyCode)
    val trial = trialLabel(option)

    Box(modifier = Modifier.fillMaxWidth().padding(top = if (badge != null) 10.dp else 0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (selected) ProPalette.cardRaised else ProPalette.card)
                .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ProPalette.coral else ProPalette.cardBorder), shape)
                .clickable(role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(24.dp).clip(CircleShape)
                    .background(if (selected) ProPalette.coral else ProPalette.pillDark),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(FgIcons.Check), contentDescription = null, tint = if (selected) ProPalette.onCoral else ProPalette.textMuted, modifier = Modifier.size(15.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = ProPalette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (trial != null) {
                    Surface(shape = RoundedCornerShape(6.dp), color = ProPalette.trialGreenSoft) {
                        Text(trial, color = ProPalette.trialGreen, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                } else {
                    Text(stringResource(R.string.paywall_no_trial), color = ProPalette.textMuted, fontSize = 11.5.sp)
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.paywall_price_per_month, perMonth), color = ProPalette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                billed?.let { Text(it, color = ProPalette.textMuted, fontSize = 12.sp) }
            }
        }
        badge?.let {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (option.plan == SubscriptionPlan.YEARLY) ProPalette.coral else ProPalette.pillDark,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-14).dp, y = (-10).dp)
            ) {
                Text(it, color = ProPalette.onCoral, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
            }
        }
    }
}

/** Horizontally scrolled highlight card (no invented user names or ratings). */
@Composable
internal fun HighlightCard(title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(240.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(ProPalette.card)
            .border(1.dp, ProPalette.cardBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Image(painterResource(R.drawable.ic_pro_crown), contentDescription = null, modifier = Modifier.size(22.dp))
        Text(title, color = ProPalette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(body, color = ProPalette.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}
