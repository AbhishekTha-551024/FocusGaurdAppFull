package com.focusguard.app.feature.session.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.policy.AllowedAppPreset
import com.focusguard.app.domain.policy.EssentialAppEntry
import com.focusguard.app.ui.components.AppIconView

@Composable
internal fun AllowedAppsHeader(onDismiss: () -> Unit) {
    val c = FocusTheme.colors
    val sz = FocusTheme.sizes
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Surface(shape = CircleShape, color = c.accentSoft, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = c.accent, modifier = Modifier.size(sz.iconMd))
                }
            }
            Spacer(Modifier.width(FocusTheme.spacing.md))
            Column {
                Text(
                    text = stringResource(R.string.allowed_apps_picker_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary
                )
                Text(
                    text = stringResource(R.string.allowed_apps_picker_subtitle),
                    fontSize = 12.sp,
                    color = c.textSecondary
                )
            }
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(sz.touchTargetMin)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.allowed_apps_close_cd), tint = c.textMuted)
        }
    }
}

@Composable
internal fun EssentialAppsChipsSection(essentialApps: List<EssentialAppEntry>) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.allowed_apps_essentials_header),
            color = c.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = c.accent, modifier = Modifier.size(12.dp))
                        Text(entry.roleLabel, color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.allowed_apps_presets_header),
            color = c.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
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
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(r.pill))
                        .clickable { onApplyPreset(preset) }
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(labelRes), color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmptySelectionEssentialsBanner() {
    val c = FocusTheme.colors
    Surface(
        shape = RoundedCornerShape(FocusTheme.radii.tile),
        color = c.accentSoft,
        border = BorderStroke(FocusTheme.sizes.borderHairline, c.accentBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Info, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
            Text(stringResource(R.string.allowed_apps_empty_banner), color = c.textSecondary, fontSize = 11.5.sp)
        }
    }
}

@Composable
internal fun AllowedAppPickerRow(
    app: AppInfo,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    Surface(
        shape = RoundedCornerShape(r.tile),
        color = if (isSelected) c.accentSoft else c.surface2,
        border = BorderStroke(1.dp, if (isSelected) c.accentBorder else c.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = FocusTheme.sizes.touchTargetMin)
            .clip(RoundedCornerShape(r.tile))
            .clickable { onToggle() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconView(packageName = app.packageName, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    color = c.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    color = c.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = c.accent, checkmarkColor = c.onAccent, uncheckedColor = c.textMuted)
            )
        }
    }
}
