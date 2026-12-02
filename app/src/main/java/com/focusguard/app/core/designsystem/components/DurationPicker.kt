package com.focusguard.app.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.feedback.FocusFeedbackController
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlin.math.roundToInt

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DurationPickerFeedbackEntryPoint {
    fun focusFeedbackController(): FocusFeedbackController
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DurationPicker(
    selectedValue: Int?,
    range: IntRange,
    presets: List<Int>,
    rangeHint: String,
    formatValue: @Composable (Int) -> String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    customSelected: Boolean = false,
    onCustom: (() -> Unit)? = null,
    customInput: @Composable (() -> Unit)? = null
) {
    val colors = FocusTheme.colors
    val spacing = FocusTheme.spacing
    val sizes = FocusTheme.sizes
    val view = LocalView.current
    val application = LocalContext.current.applicationContext
    val feedback = LocalFocusFeedback.current ?: remember(application) {
        EntryPointAccessors.fromApplication<DurationPickerFeedbackEntryPoint>(application).focusFeedbackController()
    }
    val reducedMotion = rememberReducedMotion()
    val sliderValue = selectedValue ?: range.first
    val sliderLabel = stringResource(R.string.duration_picker_adjust)

    fun select(next: Int, preset: Boolean = false) {
        onValueChange(next)
        if (!reducedMotion && next != selectedValue) {
            if (preset) feedback.onPresetSnap(view) else feedback.onDialDetent(isMajor = false, view = view)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FocusTheme.radii.heroCard),
        color = colors.surface1,
        contentColor = colors.textPrimary,
        border = BorderStroke(sizes.borderHairline, colors.accentBorder)
    ) {
        Column(
            Modifier.padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                selectedValue?.let { formatValue(it) } ?: rangeHint,
                color = if (selectedValue == null) colors.textSecondary else colors.accent,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterHorizontally),
                maxItemsInEachRow = 4
            ) {
                val chipColors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.surface2,
                    labelColor = colors.textPrimary,
                    selectedContainerColor = colors.accent,
                    selectedLabelColor = colors.onAccent
                )
                presets.forEach { preset ->
                    FilterChip(
                        selected = !customSelected && selectedValue == preset,
                        onClick = { select(preset, preset = true) },
                        label = { Text(formatValue(preset)) },
                        enabled = enabled,
                        colors = chipColors,
                        modifier = Modifier.heightIn(min = sizes.touchTargetMin)
                    )
                }
                if (onCustom != null) {
                    FilterChip(
                        selected = customSelected,
                        onClick = onCustom,
                        label = { Text(stringResource(R.string.duration_picker_custom)) },
                        enabled = enabled,
                        colors = chipColors,
                        modifier = Modifier.heightIn(min = sizes.touchTargetMin)
                    )
                }
            }

            if (customSelected && customInput != null) {
                customInput()
            } else {
                Slider(
                    value = sliderValue.toFloat(),
                    onValueChange = { select(it.roundToInt()) },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    enabled = enabled,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.surface2
                    ),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = sliderLabel }
                )
            }
            if (selectedValue != null) {
                Text(rangeHint, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
