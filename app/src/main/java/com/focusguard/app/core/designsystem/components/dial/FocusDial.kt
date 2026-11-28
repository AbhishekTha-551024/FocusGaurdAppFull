package com.focusguard.app.core.designsystem.components.dial

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import com.focusguard.app.core.designsystem.theme.FocusTimeDisplayStyle
import com.focusguard.app.domain.dial.DialDetentPolicy
import kotlin.math.roundToInt

/**
 * Tactile circular duration dial with 60 radial detents, segmented hour arc,
 * soft preset magnetism, multi-revolution drag wrap, and center-disc fine-tune access.
 */
@Composable
fun FocusDial(
    totalMinutes: Int,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minMinutes: Int = DialDetentPolicy.MIN_MINUTES,
    maxMinutes: Int = DialDetentPolicy.MAX_MINUTES,
    presets: List<Int> = DialDetentPolicy.QUICK_PRESETS,
    dialSize: Dp = 248.dp,
    onCenterTap: (() -> Unit)? = null
) {
    val c = FocusTheme.colors
    val dial = FocusTheme.dial
    val feedback = LocalFocusFeedback.current
    val composeHaptic = LocalHapticFeedback.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    val textMeasurer = rememberTextMeasurer()

    val safeMinutes = totalMinutes.coerceIn(minMinutes, maxMinutes)
    val latestMinutes by rememberUpdatedState(safeMinutes)
    val latestOnChange by rememberUpdatedState(onMinutesChange)

    val completedHours = (safeMinutes - 1) / DialDetentPolicy.MINUTES_PER_REVOLUTION
    val minuteArcPosition = ((safeMinutes - 1) % DialDetentPolicy.MINUTES_PER_REVOLUTION) + 1
    val targetSweepDeg = minuteArcPosition * DialDetentPolicy.DEGREES_PER_MINUTE

    var isDragging by remember { mutableStateOf(false) }
    var hitBoundary by remember { mutableStateOf(false) }
    val sweepAngleDeg by animateFloatAsState(
        targetValue = targetSweepDeg,
        animationSpec = if (isDragging || reducedMotion) snap() else FocusMotion.tactileSpring(),
        label = "dialSweep"
    )
    val centerScale by animateFloatAsState(
        targetValue = if (isDragging) 0.985f else 1f,
        animationSpec = FocusMotion.tactileSpring(),
        label = "centerScale"
    )

    val numeralLabels = remember { listOf("60", "10", "20", "30", "40", "50") }
    val numeralLayouts = remember(dial, textMeasurer) {
        numeralLabels.map { label ->
            textMeasurer.measure(
                text = label,
                style = TextStyle(
                    fontFamily = FocusMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }

    val dialA11yLabel = stringResource(R.string.focus_dial_a11y_label, FocusDialGeometry.formatDurationSummary(safeMinutes))

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(dialSize)
                .semantics {
                    contentDescription = dialA11yLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = safeMinutes.toFloat(),
                        range = minMinutes.toFloat()..maxMinutes.toFloat(),
                        steps = 0
                    )
                    setProgress { target ->
                        val next = target.roundToInt().coerceIn(minMinutes, maxMinutes)
                        if (next != latestMinutes) {
                            latestOnChange(next)
                            true
                        } else {
                            false
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(minMinutes, maxMinutes) {
                        var lastAngle = 0f
                        var remainderDeg = 0f
                        var lastMoveNanos = 0L
                        var lastMagneticPreset: Int? = null
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                isDragging = true
                                hitBoundary = false
                                val center = Offset(size.width / 2f, size.height / 2f)
                                lastAngle = FocusDialGeometry.touchAngleClockwiseDeg(startOffset, center)
                                remainderDeg = 0f
                                lastMoveNanos = System.nanoTime()
                                feedback?.resetBurstLimiter()
                            },
                            onDragEnd = {
                                isDragging = false
                                hitBoundary = false
                                lastMagneticPreset = null
                            },
                            onDragCancel = {
                                isDragging = false
                                hitBoundary = false
                                lastMagneticPreset = null
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val currentAngle = FocusDialGeometry.touchAngleClockwiseDeg(change.position, center)
                                val delta = DialDetentPolicy.shortestAngleDelta(lastAngle, currentAngle)
                                lastAngle = currentAngle

                                val nowNanos = System.nanoTime()
                                val dtSec = ((nowNanos - lastMoveNanos).coerceAtLeast(1_000_000L)) / 1_000_000_000f
                                lastMoveNanos = nowNanos
                                val velocityDegPerSec = delta / dtSec

                                val (stepped, nextRemainder) = DialDetentPolicy.applyAngleStep(
                                    currentTotalMinutes = latestMinutes,
                                    angleDeltaDeg = delta,
                                    remainderDeg = remainderDeg,
                                    minMinutes = minMinutes,
                                    maxMinutes = maxMinutes
                                )
                                remainderDeg = nextRemainder

                                if (stepped == latestMinutes && ((latestMinutes == minMinutes && delta < -6f) || (latestMinutes == maxMinutes && delta > 6f))) {
                                    if (!hitBoundary) {
                                        hitBoundary = true
                                        feedback?.onBoundaryBump(view)
                                    }
                                    return@detectDragGestures
                                }
                                hitBoundary = false

                                val candidate = DialDetentPolicy.applyPresetMagnetism(
                                    rawMinutes = stepped,
                                    angularVelocityDegPerSec = velocityDegPerSec,
                                    presets = presets
                                )
                                if (candidate != latestMinutes) {
                                    latestOnChange(candidate)
                                    if (candidate in presets && candidate != stepped && lastMagneticPreset != candidate) {
                                        lastMagneticPreset = candidate
                                        feedback?.onPresetSnap(view)
                                    } else {
                                        lastMagneticPreset = null
                                        val major = DialDetentPolicy.isMajorDetent(candidate)
                                        if (feedback != null) {
                                            feedback.onDialDetent(major, view, nowNanos)
                                        } else {
                                            composeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(minMinutes, maxMinutes) {
                        detectTapGestures { offset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = (offset - center).getDistance()
                            val minDim = kotlin.math.min(size.width, size.height).toFloat()
                            if (radius <= minDim * 0.27f) {
                                onCenterTap?.invoke()
                                return@detectTapGestures
                            }
                            val angle = FocusDialGeometry.touchAngleClockwiseDeg(offset, center)
                            val tappedMinuteInHour = (angle / DialDetentPolicy.DEGREES_PER_MINUTE).roundToInt().coerceIn(1, 60)
                            val hourOffset = ((latestMinutes - 1) / 60) * 60
                            val target = (hourOffset + tappedMinuteInHour).coerceIn(minMinutes, maxMinutes)
                            if (target != latestMinutes) {
                                latestOnChange(target)
                                if (target in presets) {
                                    feedback?.onPresetSnap(view)
                                } else {
                                    feedback?.onDialDetent(DialDetentPolicy.isMajorDetent(target), view)
                                }
                            }
                        }
                    }
            ) {
                drawFocusDialCanvas(dial, sweepAngleDeg, completedHours, numeralLayouts)
            }

            Surface(
                shape = CircleShape,
                color = dial.centerDisc,
                border = BorderStroke(1.2.dp, dial.centerBorder),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(dialSize * 0.52f)
                    .graphicsLayer {
                        scaleX = centerScale
                        scaleY = centerScale
                    }
                    .clip(CircleShape)
                    .clickable(enabled = onCenterTap != null) { onCenterTap?.invoke() }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = FocusDialGeometry.formatDialClock(safeMinutes),
                        style = FocusTimeDisplayStyle.copy(fontSize = 30.sp, lineHeight = 32.sp),
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (completedHours > 0) {
                            stringResource(R.string.focus_dial_hour_ring_badge, completedHours + 1)
                        } else {
                            stringResource(R.string.focus_dial_tap_edit)
                        },
                        color = if (completedHours > 0) c.accent else c.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }

        FocusDialPresetRow(
            presets = presets,
            selectedMinutes = safeMinutes,
            onSelectPreset = { mins ->
                val clamped = mins.coerceIn(minMinutes, maxMinutes)
                if (clamped != safeMinutes) {
                    onMinutesChange(clamped)
                    feedback?.onPresetSnap(view)
                }
            }
        )
    }
}
