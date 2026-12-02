package com.focusguard.app.core.designsystem.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.feedback.FocusFeedbackController
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.designsystem.theme.focusPageBackground
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DurationPickerFeedbackEntryPoint {
    fun focusFeedbackController(): FocusFeedbackController
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DurationPicker(
    title: String,
    rangeHint: String,
    initialValue: Int,
    range: IntRange,
    presets: List<Int>,
    formatValue: @Composable (Int) -> String,
    onBack: () -> Unit,
    onSave: suspend (Int) -> Int?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    showSlider: Boolean = false
) {
    val spacing = FocusTheme.spacing
    val touchTarget = FocusTheme.sizes.touchTargetMin
    val colors = FocusTheme.colors
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val application = LocalContext.current.applicationContext
    val feedback = LocalFocusFeedback.current ?: remember(application) {
        EntryPointAccessors.fromApplication<DurationPickerFeedbackEntryPoint>(application).focusFeedbackController()
    }
    val reducedMotion = rememberReducedMotion()
    var value by rememberSaveable { mutableIntStateOf(initialValue) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun updateValue(next: Int, preset: Boolean = false) {
        if (saving || next !in range || next == value) return
        value = next
        error = null
        if (!reducedMotion) {
            if (preset) feedback.onPresetSnap(view) else feedback.onDialDetent(isMajor = false, view = view)
        }
    }

    BackHandler { if (!saving) onBack() }
    Column(
        modifier.fillMaxSize().focusPageBackground().padding(horizontal = spacing.lg)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !saving, modifier = Modifier.size(touchTarget)) {
                Icon(
                    painterResource(FgIcons.ArrowBack),
                    stringResource(R.string.duration_picker_back),
                    tint = if (saving) colors.textDisabled else colors.textPrimary
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() }
            )
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                    .padding(vertical = spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.md, Alignment.Bottom)
            ) {
                if (subtitle != null) {
                    Text(subtitle, color = colors.textSecondary, textAlign = TextAlign.Center)
                }
                Text(
                    formatValue(value),
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(rangeHint, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    maxItemsInEachRow = 3
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = value == preset,
                            onClick = { updateValue(preset, preset = true) },
                            label = { Text(formatValue(preset)) },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = touchTarget)
                        )
                    }
                }

                if (showSlider) {
                    Slider(
                        value = value.toFloat(),
                        onValueChange = { updateValue(it.roundToInt()) },
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = title },
                        enabled = !saving,
                        valueRange = range.first.toFloat()..range.last.toFloat()
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                    DurationStepButton(
                        label = "−",
                        description = stringResource(R.string.duration_picker_decrease),
                        enabled = !saving && value > range.first,
                        onClick = { updateValue(value - 1) }
                    )
                    DurationStepButton(
                        label = "+",
                        description = stringResource(R.string.duration_picker_increase),
                        enabled = !saving && value < range.last,
                        onClick = { updateValue(value + 1) }
                    )
                }
                error?.let {
                    Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = colors.danger)
                }
            }
        }

        Button(
            enabled = !saving && value != initialValue && value in range,
            modifier = Modifier.fillMaxWidth().padding(vertical = spacing.sm).heightIn(min = touchTarget),
            onClick = {
                saving = true
                scope.launch {
                    try {
                        error = onSave(value)
                    } finally {
                        saving = false
                    }
                }
            }
        ) {
            Text(stringResource(if (saving) R.string.duration_picker_saving else R.string.duration_picker_save))
        }
    }
}

@Composable
private fun DurationStepButton(label: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = FocusTheme.colors
    OutlinedIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.outlinedIconButtonColors(
            contentColor = colors.textPrimary,
            disabledContentColor = colors.textDisabled
        ),
        border = BorderStroke(
            FocusTheme.sizes.borderHairline,
            if (enabled) colors.borderStrong else colors.borderSubtle
        ),
        modifier = Modifier.size(FocusTheme.sizes.touchTargetMin).semantics { contentDescription = description }
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics {})
    }
}
