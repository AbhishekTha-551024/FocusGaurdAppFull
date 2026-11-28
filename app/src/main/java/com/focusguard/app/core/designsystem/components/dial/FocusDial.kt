package com.focusguard.app.core.designsystem.components.dial

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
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
import com.focusguard.app.core.designsystem.theme.FocusTimeDisplayStyle
import com.focusguard.app.domain.dial.DialDetentPolicy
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
    onCenterTap: (() -> Unit)? = null
) {
    val c = FocusTheme.colors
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
    val latestMinutes by rememberUpdatedState(safeMinutes)
    val latestOnChange by rememberUpdatedState(onMinutesChange)

    val minAngleDeg = DialDetentPolicy.minutesToAngleDeg(minMinutes)
    val maxAngleDeg = DialDetentPolicy.minutesToAngleDeg(maxMinutes)
    val angleAnim = remember { Animatable(DialDetentPolicy.minutesToAngleDeg(safeMinutes)) }
    val isDraggingState = remember { mutableStateOf(false) }
    val isGestureDrivingState = remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        feedback?.warmup()
    }

    LaunchedEffect(safeMinutes) {
        if (!isGestureDrivingState.value) {
            val target = DialDetentPolicy.minutesToAngleDeg(safeMinutes)
            if (abs(angleAnim.value - target) > 0.5f) {
                angleAnim.animateTo(
                    targetValue = target,
                    animationSpec = if (reducedMotion) snap() else FocusMotion.dialSnapSpring()
                )
            }
        }
    }

    val centerScale by animateFloatAsState(
        targetValue = if (isDraggingState.value && !reducedMotion) 0.985f else 1f,
        animationSpec = FocusMotion.tactileSpring(),
        label = "centerScale"
    )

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

    val dialA11yLabel = stringResource(R.string.focus_dial_a11y_label, FocusDialGeometry.formatDurationSummary(safeMinutes))

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FocusTheme.spacing.md)
    ) {
        Box(
            modifier = Modifier
                .size(resolvedDialSize)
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
                            feedback?.onDialDetent(DialDetentPolicy.isMajorDetent(next), view)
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
                    .focusDialInput(
                        minMinutes = minMinutes,
                        maxMinutes = maxMinutes,
                        presets = presets,
                        reducedMotion = reducedMotion,
                        angleAnim = angleAnim,
                        isDraggingState = isDraggingState,
                        isGestureDrivingState = isGestureDrivingState,
                        currentMinutesProvider = { latestMinutes },
                        onMinutesChange = { latestOnChange(it) },
                        onCenterTap = onCenterTap,
                        feedback = feedback,
                        composeHaptic = composeHaptic,
                        view = view,
                        scope = coroutineScope
                    )
            ) {
                drawFocusDialCanvas(
                    dial = dial,
                    unwrappedAngleDeg = angleAnim.value,
                    minAngleDeg = minAngleDeg,
                    maxAngleDeg = maxAngleDeg,
                    numeralLayouts = numeralLayouts
                )
            }

            FocusDialCenterReadout(
                safeMinutes = safeMinutes,
                dialSize = resolvedDialSize,
                centerScaleProvider = { centerScale },
                onCenterTap = onCenterTap
            )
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

@Composable
private fun FocusDialCenterReadout(
    safeMinutes: Int,
    dialSize: Dp,
    centerScaleProvider: () -> Float,
    onCenterTap: (() -> Unit)?
) {
    val c = FocusTheme.colors
    val dial = FocusTheme.dial
    val completedHours = (safeMinutes - 1) / DialDetentPolicy.MINUTES_PER_REVOLUTION
    val digitsFontSp = (dialSize.value * 0.132f).coerceIn(32f, 52f).sp
    val digitsLineSp = (digitsFontSp.value + 4f).sp

    Surface(
        shape = CircleShape,
        color = dial.centerDisc,
        border = BorderStroke(1.2.dp, dial.centerBorder),
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(dialSize * FocusDialGeometry.CENTER_DISC_VISUAL_FRACTION)
            .graphicsLayer {
                val scale = centerScaleProvider()
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(enabled = onCenterTap != null) { onCenterTap?.invoke() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = FocusDialGeometry.formatDialClock(safeMinutes),
                style = FocusTimeDisplayStyle.copy(fontSize = digitsFontSp, lineHeight = digitsLineSp),
                color = c.textPrimary,
                maxLines = 1
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (completedHours > 0) {
                    stringResource(R.string.focus_dial_hour_ring_badge, completedHours + 1)
                } else {
                    stringResource(R.string.focus_dial_tap_edit)
                },
                color = if (completedHours > 0) c.accent else c.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                maxLines = 1
            )
        }
    }
}
