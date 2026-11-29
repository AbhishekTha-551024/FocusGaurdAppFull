package com.focusguard.app.feature.settings.ui.subpages

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusColors
import com.focusguard.app.core.designsystem.theme.FocusLightColors
import com.focusguard.app.core.designsystem.theme.FocusObsidianColors
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.model.ThemeMode

@Composable
fun ThemeSettingsScreen(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
    onBack: () -> Unit
) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing

    SettingsSubPageScaffold(
        title = stringResource(R.string.settings_theme_title),
        subtitle = stringResource(R.string.settings_theme_subtitle),
        onBack = onBack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(sp.lg)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            ThemePreviewCard(
                mode = ThemeMode.SYSTEM,
                title = stringResource(R.string.settings_theme_system),
                description = stringResource(R.string.settings_theme_system_desc),
                selected = selectedMode == ThemeMode.SYSTEM,
                onClick = { onSelectMode(ThemeMode.SYSTEM) }
            )
            ThemePreviewCard(
                mode = ThemeMode.LIGHT,
                title = stringResource(R.string.settings_theme_light),
                description = stringResource(R.string.settings_theme_light_desc),
                selected = selectedMode == ThemeMode.LIGHT,
                onClick = { onSelectMode(ThemeMode.LIGHT) }
            )
            ThemePreviewCard(
                mode = ThemeMode.DARK,
                title = stringResource(R.string.settings_theme_dark),
                description = stringResource(R.string.settings_theme_dark_desc),
                selected = selectedMode == ThemeMode.DARK,
                onClick = { onSelectMode(ThemeMode.DARK) }
            )
        }
    }
}

@Composable
private fun ThemePreviewCard(
    mode: ThemeMode,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    val feedback = LocalFocusFeedback.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    val animMs = if (reducedMotion) 0 else FocusMotion.FAST_MS

    val borderColor by animateColorAsState(
        targetValue = if (selected) c.accent else c.borderSubtle,
        animationSpec = tween(animMs),
        label = "theme_card_border"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) c.accentSoft else c.surface1,
        animationSpec = tween(animMs),
        label = "theme_card_bg"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = tween(animMs),
        label = "theme_card_width"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected && !reducedMotion) 1.01f else 1.0f,
        animationSpec = tween(animMs),
        label = "theme_card_scale"
    )
    val selectedDesc = stringResource(R.string.settings_theme_selected_desc, title)

    Surface(
        shape = RoundedCornerShape(r.card),
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .defaultMinSize(minHeight = 96.dp)
            .clip(RoundedCornerShape(r.card))
            .semantics(mergeDescendants = true) {
                this.selected = selected
                if (selected) contentDescription = selectedDesc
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(sp.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            ThemeCardMiniPreview(mode = mode)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    color = if (selected) c.accent else c.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    color = c.textSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                )
            }
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = c.accent,
                    unselectedColor = c.textMuted
                )
            )
        }
    }
}

@Composable
private fun ThemeCardMiniPreview(mode: ThemeMode) {
    val c = FocusTheme.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .width(88.dp)
            .height(64.dp)
            .clip(shape)
            .background(c.background)
    ) {
        when (mode) {
            ThemeMode.LIGHT -> ThemePreviewColumn(palette = FocusLightColors, modifier = Modifier.fillMaxSize())
            ThemeMode.DARK -> ThemePreviewColumn(palette = FocusObsidianColors, modifier = Modifier.fillMaxSize())
            ThemeMode.SYSTEM -> Row(modifier = Modifier.fillMaxSize()) {
                ThemePreviewColumn(
                    palette = FocusLightColors,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                ThemePreviewColumn(
                    palette = FocusObsidianColors,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewColumn(palette: FocusColors, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(palette.background)
            .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.textPrimary)
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(5.dp))
                .background(palette.surface1)
                .padding(horizontal = 5.dp, vertical = 4.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(palette.textPrimary)
                )
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(palette.textSecondary)
                )
            }
        }
    }
}
