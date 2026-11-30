package com.focusguard.app.feature.session.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.policy.AllowedAppPreset
import com.focusguard.app.domain.policy.EssentialAppEntry

@Composable
internal fun EssentialAppsChipsSection(essentialApps: List<EssentialAppEntry>) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
        Text(
            text = stringResource(R.string.allowed_apps_essentials_header),
            color = c.textSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            essentialApps.forEach { entry ->
                Surface(
                    shape = RoundedCornerShape(r.pill),
                    color = c.surface2,
                    border = BorderStroke(FocusTheme.sizes.borderHairline, c.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = sp.md, vertical = sp.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(sp.xxs)
                    ) {
                        Icon(painter = painterResource(id = FgIcons.Lock), contentDescription = null, tint = c.accent, modifier = Modifier.size(FocusTheme.sizes.iconSm))
                        Text(entry.roleLabel, color = c.textSecondary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AllowedAppsPresetChips(onApplyPreset: (AllowedAppPreset) -> Unit) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
        Text(
            text = stringResource(R.string.allowed_apps_presets_header),
            color = c.textSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            listOf(
                AllowedAppPreset.ESSENTIALS_ONLY to R.string.allowed_apps_preset_essentials,
                AllowedAppPreset.STUDY to R.string.allowed_apps_preset_study,
                AllowedAppPreset.WORK to R.string.allowed_apps_preset_work
            ).forEach { (preset, labelRes) ->
                Surface(
                    shape = RoundedCornerShape(r.pill),
                    color = c.surface2,
                    border = BorderStroke(FocusTheme.sizes.borderHairline, c.borderStrong),
                    modifier = Modifier
                        .heightIn(min = FocusTheme.sizes.touchTargetMin)
                        .clip(RoundedCornerShape(r.pill))
                        .clickable { onApplyPreset(preset) }
                ) {
                    Box(modifier = Modifier.padding(horizontal = sp.md, vertical = sp.sm), contentAlignment = Alignment.Center) {
                        Text(stringResource(labelRes), color = c.textPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmptySelectionEssentialsBanner() {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    Surface(
        shape = RoundedCornerShape(FocusTheme.radii.tile),
        color = c.accentSoft,
        border = BorderStroke(FocusTheme.sizes.borderHairline, c.accentBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = sp.md, vertical = sp.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Icon(painter = painterResource(id = FgIcons.Info), contentDescription = null, tint = c.accent, modifier = Modifier.size(FocusTheme.sizes.iconSm))
            Text(stringResource(R.string.allowed_apps_empty_banner), color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
        }
    }
}
