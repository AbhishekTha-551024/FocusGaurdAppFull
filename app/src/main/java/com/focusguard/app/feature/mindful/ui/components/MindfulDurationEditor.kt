package com.focusguard.app.feature.mindful.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.components.DurationPicker
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.policy.MindfulTimingPolicy
import kotlinx.coroutines.launch

private val breathPresets = listOf(6, 10, 30, 60, 120, 300)
private const val SECONDS_PER_MINUTE = 60

@Composable
internal fun MindfulDurationEditor(
    initialValue: Int,
    onCancel: () -> Unit,
    onSave: suspend (Int) -> Int?
) {
    val colors = FocusTheme.colors
    val spacing = FocusTheme.spacing
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var value by rememberSaveable { mutableIntStateOf(initialValue) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var customSeconds by rememberSaveable { mutableStateOf(initialValue.toString()) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    val selected = if (custom) {
        customSeconds.toIntOrNull()?.takeIf(MindfulTimingPolicy::isBreathSecondsValid)
    } else {
        value
    }

    fun cancel() {
        focus.clearFocus()
        onCancel()
    }

    BackHandler(enabled = !saving) { cancel() }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        DurationPicker(
            selectedValue = selected,
            range = MindfulTimingPolicy.breathSecondsRange,
            presets = breathPresets,
            rangeHint = stringResource(R.string.mindful_breath_range),
            formatValue = { formatMindfulBreathSeconds(it) },
            enabled = !saving,
            onValueChange = {
                value = it
                custom = false
                error = null
                focus.clearFocus()
            },
            customSelected = custom,
            onCustom = {
                if (!custom) customSeconds = value.toString()
                custom = true
            },
            customInput = {
                OutlinedTextField(
                    value = customSeconds,
                    onValueChange = {
                        customSeconds = it.filter(Char::isDigit)
                        error = null
                    },
                    enabled = !saving,
                    isError = selected == null && customSeconds.isNotEmpty(),
                    label = { Text(stringResource(R.string.mindful_custom_seconds)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
        error?.let {
            Text(stringResource(it), color = colors.danger, style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            OutlinedButton(
                onClick = ::cancel, enabled = !saving,
                modifier = Modifier.weight(1f).heightIn(min = FocusTheme.sizes.touchTargetMin)
            ) {
                Text(stringResource(R.string.duration_picker_cancel))
            }
            Button(
                onClick = {
                    val seconds = selected ?: return@Button
                    focus.clearFocus()
                    saving = true
                    scope.launch {
                        try {
                            error = onSave(seconds)
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = !saving && selected != null,
                modifier = Modifier.weight(1f).heightIn(min = FocusTheme.sizes.touchTargetMin),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Text(stringResource(if (saving) R.string.duration_picker_saving else R.string.duration_picker_save))
            }
        }
    }
}

@Composable
internal fun MindfulDurationRow(title: String, value: String, expanded: Boolean, onClick: () -> Unit) {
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
        val arrow = if (expanded) FgIcons.ChevronUp else FgIcons.ChevronDown
        Icon(painterResource(arrow), contentDescription = null, tint = colors.textSecondary)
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
