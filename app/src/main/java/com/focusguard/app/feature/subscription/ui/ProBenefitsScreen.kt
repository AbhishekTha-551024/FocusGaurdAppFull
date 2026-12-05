package com.focusguard.app.feature.subscription.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.ProPalette

private data class ProFeature(
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
    @StringRes val description: Int,
    val isFree: Boolean = false
)

private val proFeatures = listOf(
    ProFeature(FgIcons.Lock, R.string.pro_feature_uninstall_title, R.string.pro_feature_uninstall_desc),
    ProFeature(FgIcons.People, R.string.pro_feature_partner_title, R.string.pro_feature_partner_desc),
    ProFeature(FgIcons.Shield, R.string.pro_feature_tamper_title, R.string.pro_feature_tamper_desc),
    ProFeature(FgIcons.Key, R.string.pro_feature_typing_title, R.string.pro_feature_typing_desc),
    ProFeature(FgIcons.CheckCircle, R.string.pro_feature_free_title, R.string.pro_feature_free_desc, isFree = true)
)

/** Screen 1 of the Pro flow: what Pro adds (and what stays free), with a sticky "Start Pro" card. */
@Composable
fun ProBenefitsScreen(
    onStartPro: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ProPalette.canvas)
            .background(
                Brush.radialGradient(
                    colors = listOf(ProPalette.goldGlow, Color.Transparent),
                    radius = 900f
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 180.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ProTopBar(onClose = onClose)
            LaurelCrest()
            Text(
                text = stringResource(R.string.pro_headline),
                color = ProPalette.textPrimary,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.pro_subheadline),
                color = ProPalette.textSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            proFeatures.forEach { FeatureCard(it) }
        }

        StartProCard(
            onStartPro = onStartPro,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        )
    }
}

@Composable
private fun FeatureCard(feature: ProFeature) {
    val accent = if (feature.isFree) ProPalette.trialGreen else ProPalette.gold
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ProPalette.card)
            .border(1.dp, ProPalette.cardBorder, shape)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.08f)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(feature.icon), contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(feature.title),
                    color = ProPalette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (feature.isFree) {
                    Surface(shape = RoundedCornerShape(6.dp), color = ProPalette.trialGreenSoft) {
                        Text(
                            stringResource(R.string.pro_free_badge),
                            color = ProPalette.trialGreen,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(stringResource(feature.description), color = ProPalette.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun StartProCard(onStartPro: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(ProPalette.cardRaised)
            .border(1.dp, ProPalette.cardBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.pro_cta_card_text),
            color = ProPalette.textPrimary,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .shadow(12.dp, RoundedCornerShape(50), ambientColor = ProPalette.coralGlow, spotColor = ProPalette.coral)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(ProPalette.coral, ProPalette.coralDeep)))
                .clickable(role = Role.Button, onClick = onStartPro)
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.pro_cta_start), color = ProPalette.onCoral, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.width(8.dp))
            Icon(painterResource(FgIcons.ArrowForward), contentDescription = null, tint = ProPalette.onCoral, modifier = Modifier.size(20.dp))
        }
    }
}
