package com.focusguard.app.feature.settings.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusColors
import com.focusguard.app.core.designsystem.theme.FocusLightColors
import com.focusguard.app.core.designsystem.theme.FocusObsidianColors
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.model.ThemeMode

/**
 * Three-option theme selector (System / Light / Dark) with live miniature preview surfaces,
 * synced tactile feedback, and reduced-motion-safe selection transitions.
 */
@Composable
fun ThemeSelectorCard(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = sp.lg, vertical = sp.md),
        verticalArrangement = Arrangement.spacedBy(sp.md)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.settings_theme_title),
                color = c.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.settings_theme_subtitle),
                color = c.textSecondary,
                fontSize = 12.5.sp,
                lineHeight = 17.sp
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            ThemeOptionTile(
                mode = ThemeMode.SYSTEM,
                label = stringResource(R.string.settings_theme_system),
                selected = selectedMode == ThemeMode.SYSTEM,
                onClick = { onSelectMode(ThemeMode.SYSTEM) },
                modifier = Modifier.weight(1f)
            )
            ThemeOptionTile(
                mode = ThemeMode.LIGHT,
                label = stringResource(R.string.settings_theme_light),
                selected = selectedMode == ThemeMode.LIGHT,
                onClick = { onSelectMode(ThemeMode.LIGHT) },
                modifier = Modifier.weight(1f)
            )
            ThemeOptionTile(
                mode = ThemeMode.DARK,
                label = stringResource(R.string.settings_theme_dark),
                selected = selectedMode == ThemeMode.DARK,
                onClick = { onSelectMode(ThemeMode.DARK) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ThemeOptionTile(
    mode: ThemeMode,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    val feedback = LocalFocusFeedback.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    val animMs = if (reducedMotion) 0 else FocusMotion.FAST_MS
    val selectedStateDesc = stringResource(R.string.settings_theme_selected_desc, label)

    val borderColor by animateColorAsState(
        targetValue = if (selected) c.accent else c.borderSubtle,
        animationSpec = tween(animMs),
        label = "theme_tile_border"
    )
    val tileContainer by animateColorAsState(
        targetValue = if (selected) c.accentSoft else c.surface2,
        animationSpec = tween(animMs),
        label = "theme_tile_bg"
    )

    Surface(
        shape = RoundedCornerShape(FocusTheme.radii.tile),
        color = tileContainer,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 96.dp)
            .clip(RoundedCornerShape(FocusTheme.radii.tile))
            .semantics(mergeDescendants = true) {
                this.selected = selected
                if (selected) contentDescription = selectedStateDesc
            }
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) {
                        feedback?.onToggleChange(true, view)
                        onClick()
                    }
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeMiniPreview(mode = mode)
            Text(
                text = label,
                color = if (selected) c.accent else c.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemeMiniPreview(mode: ThemeMode) {
    val c = FocusTheme.colors
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(c.background)
    ) {
        when (mode) {
            ThemeMode.LIGHT -> MiniSurfaceColumn(palette = FocusLightColors, modifier = Modifier.fillMaxSize())
            ThemeMode.DARK -> MiniSurfaceColumn(palette = FocusObsidianColors, modifier = Modifier.fillMaxSize())
            ThemeMode.SYSTEM -> Row(modifier = Modifier.fillMaxSize()) {
                MiniSurfaceColumn(
                    palette = FocusLightColors,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                MiniSurfaceColumn(
                    palette = FocusObsidianColors,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun MiniSurfaceColumn(palette: FocusColors, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(palette.background)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.textPrimary)
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.surface1)
                .padding(horizontal = 4.dp, vertical = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(palette.textSecondary)
            )
        }
    }
}
