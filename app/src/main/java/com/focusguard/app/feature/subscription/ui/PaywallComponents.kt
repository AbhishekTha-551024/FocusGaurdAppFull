package com.focusguard.app.feature.subscription.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.subscription.domain.PlanOption

@Composable
internal fun PaywallBenefitRow(@DrawableRes icon: Int, title: String, subtitle: String) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    Surface(
        shape = RoundedCornerShape(r.card),
        color = c.surface1,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(sp.md),
            horizontalArrangement = Arrangement.spacedBy(sp.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(c.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(painter = painterResource(id = icon), contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(text = subtitle, color = c.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }
}

@Composable
internal fun PaywallPlanCard(option: PlanOption, selected: Boolean, onClick: () -> Unit) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    Surface(
        shape = RoundedCornerShape(r.card),
        color = if (selected) c.accentSoft else c.surface1,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.borderSubtle),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(r.card)).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(sp.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = option.title, color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    option.badgeLabel?.let { badge ->
                        Surface(shape = RoundedCornerShape(r.pill), color = c.accent) {
                            Text(
                                text = badge,
                                color = c.onAccent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                option.freeTrialLabel?.let { trial ->
                    Text(text = trial, color = c.success, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = option.priceLabel, color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(text = option.periodLabel, color = c.textMuted, fontSize = 11.5.sp)
            }
        }
    }
}

@Composable
internal fun DebugOverrideBar(currentOverride: Boolean?, onSelectOverride: (Boolean?) -> Unit) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    Surface(
        shape = RoundedCornerShape(r.tile),
        color = c.surface2,
        border = BorderStroke(1.dp, c.borderStrong),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = stringResource(R.string.paywall_debug_section), color = c.warning, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple(null, R.string.paywall_debug_sdk, currentOverride == null),
                    Triple(false, R.string.paywall_debug_free, currentOverride == false),
                    Triple(true, R.string.paywall_debug_pro, currentOverride == true)
                ).forEach { (value, labelRes, isActive) ->
                    OutlinedButton(
                        onClick = { onSelectOverride(value) },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isActive) c.accentSoft else c.surface1,
                            contentColor = if (isActive) c.accent else c.textSecondary
                        ),
                        border = BorderStroke(1.dp, if (isActive) c.accent else c.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Text(text = stringResource(labelRes), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
