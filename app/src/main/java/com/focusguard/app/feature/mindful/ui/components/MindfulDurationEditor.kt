package com.focusguard.app.feature.mindful.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.components.DurationPicker
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusGuardTheme
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.model.ThemeMode
import com.focusguard.app.domain.policy.MindfulTimingPolicy
import com.focusguard.app.feature.mindful.ui.MindfulDurationTarget

private val breathPresets = listOf(6, 10, 30, 60, 120, 300)
private val allowancePresets = listOf(1, 5, 10, 15, 30, 60)
private const val SECONDS_PER_MINUTE = 60

@Composable
internal fun MindfulDurationEditor(
    target: MindfulDurationTarget,
    initialValue: Int,
    onBack: () -> Unit,
    onSave: suspend (Int) -> Int?
) {
    FocusGuardTheme(themeMode = ThemeMode.DARK) {
        when (target) {
            is MindfulDurationTarget.Allowance -> DurationPicker(
                title = stringResource(R.string.mindful_allowance_duration),
                subtitle = target.appName,
                rangeHint = stringResource(R.string.mindful_allowance_range),
                initialValue = initialValue,
                range = MindfulTimingPolicy.allowanceMinutesRange,
                presets = allowancePresets,
                formatValue = { stringResource(R.string.duration_value_minutes, it) },
                onBack = onBack,
                onSave = onSave
            )
            MindfulDurationTarget.Breath -> DurationPicker(
                title = stringResource(R.string.mindful_breath_duration),
                rangeHint = stringResource(R.string.mindful_breath_range),
                initialValue = initialValue,
                range = MindfulTimingPolicy.breathSecondsRange,
                presets = breathPresets,
                formatValue = { formatMindfulBreathSeconds(it) },
                showSlider = true,
                onBack = onBack,
                onSave = onSave
            )
        }
    }
}

@Composable
internal fun MindfulDurationRow(title: String, value: String, onClick: () -> Unit) {
    val colors = FocusTheme.colors
    val spacing = FocusTheme.spacing
    Row(
        Modifier.fillMaxWidth().heightIn(min = FocusTheme.sizes.rowSingle)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = spacing.sm, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        Icon(painterResource(FgIcons.ChevronRight), contentDescription = null, tint = colors.textSecondary)
    }
}

@Composable
internal fun formatMindfulBreathSeconds(seconds: Int): String {
    val minutes = seconds / SECONDS_PER_MINUTE
    val remainder = seconds % SECONDS_PER_MINUTE
    return when {
        minutes == 0 -> stringResource(R.string.duration_value_seconds, remainder)
        remainder == 0 -> stringResource(R.string.duration_value_minutes, minutes)
        else -> stringResource(R.string.duration_value_minutes_seconds, minutes, remainder)
    }
}
