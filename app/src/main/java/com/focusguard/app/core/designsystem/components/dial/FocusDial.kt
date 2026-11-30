package com.focusguard.app.core.designsystem.components.dial

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusMonoFontFamily
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.dial.DialDetentPolicy
import kotlinx.coroutines.Job
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Tactile circular duration dial with continuous draw-phase handle motion, 60 radial detents,
 * VelocityTracker + decay fling + spring snap, rubber-band boundaries, and accessible stepper access.
 */
@Composable
fun FocusDial(
    totalMinutes: Int,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minMinutes: Int = DialDetentPolicy.MIN_MINUTES,
    maxMinutes: Int = DialDetentPolicy.MAX_MINUTES,
    presets: List<Int> = DialDetentPolicy.QUICK_PRESETS,
    dialSize: Dp? = null,
    onOpenStepper: () -> Unit
) {
    val dial = FocusTheme.dial
    val feedback = LocalFocusFeedback.current
    val composeHaptic = LocalHapticFeedback.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    val textMeasurer = rememberTextMeasurer()
    val coroutineScope = rememberCoroutineScope()

    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
    val resolvedDialSize = dialSize ?: minOf(
        screenWidthDp * FocusDialGeometry.PHONE_WIDTH_FRACTION,
        FocusDialGeometry.MAX_TABLET_DIAL_DP.dp
    )

    val safeMinutes = totalMinutes.coerceIn(minMinutes, maxMinutes)
    val latestOnChange by rememberUpdatedState(onMinutesChange)

    val minAngleDeg = DialDetentPolicy.minutesToAngleDeg(minMinutes)
    val maxAngleDeg = DialDetentPolicy.minutesToAngleDeg(maxMinutes)
    val initialAngle = DialDetentPolicy.minutesToAngleDeg(safeMinutes)
    val angleAnim = remember { Animatable(initialAngle) }
    val dragAngleState = remember { mutableFloatStateOf(initialAngle) }
    val isDraggingState = remember { mutableStateOf(false) }
    val isGestureDrivingState = remember { mutableStateOf(false) }
    val displayedMinutesState = remember { mutableIntStateOf(safeMinutes) }
    val activeRingJob = remember { mutableStateOf<Job?>(null) }
    var hourAnchor by remember { mutableStateOf<Int?>(null) }
    val hoursOpen = hourAnchor != null
    BackHandler(enabled = hoursOpen) { hourAnchor = null }

    LaunchedEffect(Unit) {
        feedback?.warmup()
    }

    LaunchedEffect(safeMinutes, hoursOpen) {
        if (!isGestureDrivingState.value) {
            displayedMinutesState.intValue = safeMinutes
            val target = DialDetentPolicy.minutesToAngleDeg(safeMinutes)
            if (abs(angleAnim.value - target) > 0.5f) {
                angleAnim.animateTo(
                    targetValue = target,
                    animationSpec = if (reducedMotion || hoursOpen) snap() else FocusMotion.dialSnapSpring()
                )
            }
        }
    }


    val numeralFontSizeSp = (resolvedDialSize.value * 0.041f).coerceIn(12f, 16f).sp
    val numeralLabels = remember { listOf("60", "10", "20", "30", "40", "50") }
    val numeralLayouts = remember(dial, textMeasurer, numeralFontSizeSp) {
        numeralLabels.map { label ->
            textMeasurer.measure(
                text = label,
                style = TextStyle(
                    fontFamily = FocusMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = numeralFontSizeSp,
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }

    val a11yTemplate = stringResource(R.string.focus_dial_a11y_label, "%s")

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FocusTheme.spacing.md)
    ) {
        Box(modifier = Modifier.size(resolvedDialSize), contentAlignment = Alignment.Center) {
            val ringInput = if (hoursOpen) Modifier else Modifier
                    .semantics {
                        val cur = displayedMinutesState.intValue
                        contentDescription = String.format(a11yTemplate, FocusDialGeometry.formatDurationSummary(cur))
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = cur.toFloat(),
                            range = minMinutes.toFloat()..maxMinutes.toFloat(),
                            steps = 0
                        )
                        setProgress { target ->
                            val next = target.roundToInt().coerceIn(minMinutes, maxMinutes)
                            if (next != displayedMinutesState.intValue) {
                                displayedMinutesState.intValue = next
                                latestOnChange(next)
                                feedback?.onDialDetent(DialDetentPolicy.isMajorDetent(next), view)
                                true
                            } else {
                                false
                            }
                        }
                    }
                    .focusDialInput(
                        minMinutes = minMinutes,
                        maxMinutes = maxMinutes,
                        presets = presets,
                        reducedMotion = reducedMotion,
                        angleAnim = angleAnim,
                        dragAngleState = dragAngleState,
                        isDraggingState = isDraggingState,
                        isGestureDrivingState = isGestureDrivingState,
                        currentMinutesProvider = { displayedMinutesState.intValue },
                        onDetentPreview = { mins -> displayedMinutesState.intValue = mins },
                        onCommitMinutes = { mins ->
                            displayedMinutesState.intValue = mins
                            latestOnChange(mins)
                        },
                        activeJob = activeRingJob,
                        feedback = feedback,
                        composeHaptic = composeHaptic,
                        view = view,
                        scope = coroutineScope
                    )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(ringInput)
                    .drawWithCache {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerEdgeR = size.minDimension / 2f - 4.dp.toPx()
                        val ambientBrush = Brush.radialGradient(
                            colors = listOf(dial.ambientGlowInner, dial.ambientGlowOuter),
                            center = center,
                            radius = outerEdgeR
                        )
                        onDrawBehind {
                            val activeAngle = if (isDraggingState.value) {
                                dragAngleState.floatValue
                            } else {
                                angleAnim.value
                            }
                            drawFocusDialCanvas(
                                dial = dial,
                                ambientBrush = ambientBrush,
                                unwrappedAngleDeg = activeAngle,
                                minAngleDeg = minAngleDeg,
                                maxAngleDeg = maxAngleDeg,
                                numeralLayouts = numeralLayouts
                            )
                        }
                    }
            )

            FocusDialCenter(
                minutes = displayedMinutesState.intValue,
                maxHours = maxMinutes / DialDetentPolicy.MINUTES_PER_REVOLUTION,
                dialSize = resolvedDialSize,
                hoursOpen = hoursOpen,
                dragging = isDraggingState.value,
                reducedMotion = reducedMotion,
                onOpen = {
                    activeRingJob.value?.cancel()
                    isDraggingState.value = false
                    isGestureDrivingState.value = false
                    val anchor = displayedMinutesState.intValue
                    hourAnchor = anchor
                    if (anchor != safeMinutes) latestOnChange(anchor)
                    feedback?.resetBurstLimiter()
                },
                onClose = { hourAnchor = null },
                onOpenStepper = {
                    hourAnchor = null
                    onOpenStepper()
                },
                onHoursChanged = { hours ->
                    hourAnchor?.let { anchor ->
                        val next = DialDetentPolicy.withHours(anchor, hours, minMinutes, maxMinutes)
                        if (next != displayedMinutesState.intValue) {
                            displayedMinutesState.intValue = next
                            latestOnChange(next)
                            feedback?.onDialDetent(isMajor = true, view = view)
                        }
                    }
                }
            )
        }

        FocusDialPresetRow(
            presets = presets,
            selectedMinutesProvider = { displayedMinutesState.intValue },
            onSelectPreset = { mins ->
                val clamped = mins.coerceIn(minMinutes, maxMinutes)
                hourAnchor = null
                if (clamped != displayedMinutesState.intValue) {
                    displayedMinutesState.intValue = clamped
                    latestOnChange(clamped)
                    feedback?.onPresetSnap(view)
                }
            }
        )
    }
}
