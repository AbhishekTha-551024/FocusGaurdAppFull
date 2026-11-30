package com.focusguard.app.core.designsystem.components.dial

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.dial.DialDetentPolicy
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun FocusDialHours(
    hours: Int,
    maxHours: Int,
    enabled: Boolean,
    reducedMotion: Boolean,
    onHoursChanged: (Int) -> Unit,
    onOpenStepper: () -> Unit,
    onDone: () -> Unit
) {
    val colors = FocusTheme.colors
    val spacing = FocusTheme.spacing
    val target = FocusTheme.sizes.touchTargetMin
    val detentPx = with(LocalDensity.current) { target.toPx() }
    var remainder by remember { mutableFloatStateOf(0f) }
    var dragHour by remember { mutableIntStateOf(hours) }
    val onHour by rememberUpdatedState(onHoursChanged)
    val drag = rememberDraggableState { delta ->
        remainder -= delta
        if (abs(remainder) >= detentPx) {
            val step = (remainder / detentPx).toInt()
            remainder -= step * detentPx
            val next = (dragHour + step).coerceIn(0, maxHours)
            if (next != dragHour) {
                dragHour = next
                onHour(next)
            }
        }
    }
    val hourLabel = stringResource(R.string.focus_dial_hours_label)
    val hourValue = stringResource(R.string.focus_dial_hour_value, hours)

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = spacing.md, vertical = spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            HourIconButton(FgIcons.Remove, R.string.focus_dial_hour_previous, enabled && hours > 0) { onHoursChanged(hours - 1) }
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxHeight()
                    .draggable(
                        state = drag,
                        enabled = enabled,
                        orientation = Orientation.Vertical,
                        onDragStarted = { dragHour = hours; remainder = 0f }
                    )
                    .semantics {
                        if (!enabled) disabled()
                        contentDescription = hourLabel
                        stateDescription = hourValue
                        progressBarRangeInfo = ProgressBarRangeInfo(hours.toFloat(), 0f..maxHours.toFloat(), (maxHours - 1).coerceAtLeast(0))
                        setProgress { requested ->
                            val next = requested.roundToInt().coerceIn(0, maxHours)
                            if (!enabled || next == hours) false else {
                                onHoursChanged(next)
                                true
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val showNeighbors = maxHeight >= target * 2
                AnimatedContent(
                    targetState = hours,
                    transitionSpec = {
                        val direction = if (targetState > initialState) 1 else -1
                        val timing = if (reducedMotion) snap<IntOffset>() else tween(FocusMotion.FAST_MS)
                        slideInVertically(timing) { it * direction } togetherWith
                            slideOutVertically(timing) { -it * direction }
                    },
                    label = "hour wheel"
                ) { current ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clearAndSetSemantics {}) {
                        if (showNeighbors) WheelHour(current - 1, current > 0, selected = false)
                        WheelHour(current, true, selected = true)
                        if (showNeighbors) WheelHour(current + 1, current < maxHours, selected = false)
                    }
                }
            }
            HourIconButton(FgIcons.Add, R.string.focus_dial_hour_next, enabled && hours < maxHours) { onHoursChanged(hours + 1) }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(spacing.xxs)
        ) {
            DialDetentPolicy.QUICK_HOURS.filter { it <= maxHours }.forEach { hour ->
                FilterChip(
                    selected = hour == hours,
                    enabled = enabled,
                    onClick = { onHoursChanged(hour) },
                    label = { Text(stringResource(R.string.focus_dial_hour_value, hour)) },
                    modifier = Modifier.heightIn(min = target),
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = colors.textPrimary,
                        selectedContainerColor = colors.accentSoft,
                        selectedLabelColor = colors.textPrimary
                    )
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            HourIconButton(FgIcons.Settings, R.string.focus_dial_hour_stepper, enabled = enabled, onClick = onOpenStepper)
            HourIconButton(FgIcons.Check, R.string.focus_dial_hours_done, enabled = enabled, onClick = onDone)
        }
    }
}

@Composable
private fun WheelHour(hour: Int, visible: Boolean, selected: Boolean) {
    val colors = FocusTheme.colors
    Text(
        text = if (visible) stringResource(R.string.focus_dial_hour_value, hour) else " ",
        color = if (selected) colors.accent else colors.textSecondary,
        style = if (selected) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodySmall,
        maxLines = 1
    )
}

@Composable
private fun HourIconButton(icon: Int, label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(FocusTheme.sizes.touchTargetMin)) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(label),
            tint = if (enabled) FocusTheme.colors.textPrimary else FocusTheme.colors.textDisabled
        )
    }
}
