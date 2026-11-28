package com.focusguard.app.core.designsystem.components.dial

import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker1D
import com.focusguard.app.core.designsystem.feedback.FocusFeedbackController
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.domain.dial.DialDetentPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.min

private const val MAX_FLING_DEG_PER_SEC = 2400f

/**
 * Continuous circular gesture handler with VelocityTracker1D decay fling, spring detent snap,
 * center-touch guard, rubber-band boundary overscroll, and multi-touch/cancel safety.
 */
internal fun Modifier.focusDialInput(
    minMinutes: Int,
    maxMinutes: Int,
    presets: List<Int>,
    reducedMotion: Boolean,
    angleAnim: Animatable<Float, AnimationVector1D>,
    dragAngleState: MutableFloatState,
    isDraggingState: MutableState<Boolean>,
    isGestureDrivingState: MutableState<Boolean>,
    currentMinutesProvider: () -> Int,
    onDetentPreview: (Int) -> Unit,
    onCommitMinutes: (Int) -> Unit,
    onCenterTap: (() -> Unit)?,
    feedback: FocusFeedbackController?,
    composeHaptic: HapticFeedback,
    view: View,
    scope: CoroutineScope
): Modifier = pointerInput(minMinutes, maxMinutes, reducedMotion) {
    val minAngleDeg = DialDetentPolicy.minutesToAngleDeg(minMinutes)
    val maxAngleDeg = DialDetentPolicy.minutesToAngleDeg(maxMinutes)
    val touchSlop = viewConfiguration.touchSlop
    var activeJob: Job? = null

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        activeJob?.cancel()
        activeJob = null
        isGestureDrivingState.value = true

        val center = Offset(size.width / 2f, size.height / 2f)
        val minDim = min(size.width, size.height).toFloat()
        val centerDiscRadiusPx = minDim * FocusDialGeometry.CENTER_DISC_HIT_FRACTION
        val minDragRadiusPx = minDim * FocusDialGeometry.MIN_DRAG_RADIUS_FRACTION
        val startDist = (down.position - center).getDistance()

        if (startDist <= centerDiscRadiusPx) {
            handleCenterDiscTouch(down.id, down.position, touchSlop, onCenterTap)
            isGestureDrivingState.value = false
            return@awaitEachGesture
        }

        val activePointerId = down.id
        var dragStarted = false
        var dragStartPos = down.position
        var releasedPos: Offset? = null
        var cancelled = false

        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == activePointerId }
            if (change == null) { cancelled = true; break }
            if (change.changedToUpIgnoreConsumed()) { releasedPos = change.position; break }
            if (!change.pressed) { cancelled = true; break }
            if ((change.position - down.position).getDistance() > touchSlop) {
                dragStarted = true
                dragStartPos = change.position
                change.consume()
                break
            }
        }

        if (!dragStarted) {
            if (!cancelled && releasedPos != null) {
                val tapAngle = FocusDialGeometry.touchAngleClockwiseDeg(releasedPos, center)
                val targetMins = DialDetentPolicy.resolveTapTargetMinutes(
                    tapAngleDeg = tapAngle,
                    currentMinutes = currentMinutesProvider(),
                    minMinutes = minMinutes,
                    maxMinutes = maxMinutes
                )
                if (targetMins != currentMinutesProvider()) {
                    onCommitMinutes(targetMins)
                    emitTargetFeedback(targetMins, presets, feedback, composeHaptic, view)
                }
                val targetAngle = DialDetentPolicy.minutesToAngleDeg(targetMins)
                activeJob = scope.launch {
                    try {
                        angleAnim.animateTo(
                            targetValue = targetAngle,
                            animationSpec = if (reducedMotion) snap() else FocusMotion.dialSnapSpring()
                        )
                    } finally {
                        isGestureDrivingState.value = false
                    }
                }
            } else {
                isGestureDrivingState.value = false
            }
            return@awaitEachGesture
        }

        var rawUnwrapped = angleAnim.value.coerceIn(minAngleDeg, maxAngleDeg)
        dragAngleState.floatValue = rawUnwrapped
        isDraggingState.value = true
        feedback?.resetBurstLimiter()
        val velocityTracker = VelocityTracker1D(isDataDifferential = true)
        var lastAngle = FocusDialGeometry.touchAngleClockwiseDeg(dragStartPos, center)
        var lastReportedMinutes = currentMinutesProvider().coerceIn(minMinutes, maxMinutes)
        var boundaryBumped = false
        var wasCancelled = false

        try {
            if (startDist >= minDragRadiusPx && (dragStartPos - center).getDistance() >= minDragRadiusPx) {
                val startAngle = FocusDialGeometry.touchAngleClockwiseDeg(down.position, center)
                val initialDelta = DialDetentPolicy.shortestAngleDelta(startAngle, lastAngle)
                rawUnwrapped += initialDelta
                dragAngleState.floatValue = rawUnwrapped.coerceIn(minAngleDeg, maxAngleDeg)
                velocityTracker.addDataPoint(down.uptimeMillis, 0f)
                velocityTracker.addDataPoint(System.nanoTime() / 1_000_000L, initialDelta)
            }

            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == activePointerId }
                if (change == null) { wasCancelled = true; break }
                if (change.changedToUpIgnoreConsumed()) { change.consume(); break }
                if (!change.pressed) { wasCancelled = true; break }
                if (change.position != change.previousPosition) {
                    change.consume()
                    if ((change.position - center).getDistance() >= minDragRadiusPx) {
                        val currentAngle = FocusDialGeometry.touchAngleClockwiseDeg(change.position, center)
                        val delta = DialDetentPolicy.shortestAngleDelta(lastAngle, currentAngle)
                        lastAngle = currentAngle
                        rawUnwrapped += delta
                        velocityTracker.addDataPoint(change.uptimeMillis, delta)

                        val visualAngle = computeRubberBandVisual(
                            rawUnwrapped = rawUnwrapped,
                            minAngleDeg = minAngleDeg,
                            maxAngleDeg = maxAngleDeg,
                            alreadyBumped = boundaryBumped,
                            onBoundaryBump = {
                                boundaryBumped = true
                                feedback?.onBoundaryBump(view)
                            },
                            onInsideBounds = { boundaryBumped = false }
                        )
                        dragAngleState.floatValue = visualAngle

                        val steppedMinutes = DialDetentPolicy.angleToNearestMinute(rawUnwrapped, minMinutes, maxMinutes)
                        if (steppedMinutes != lastReportedMinutes) {
                            val detentNanos = System.nanoTime()
                            lastReportedMinutes = steppedMinutes
                            onDetentPreview(steppedMinutes)
                            emitDetentFeedback(steppedMinutes, detentNanos, feedback, composeHaptic, view)
                        }
                    }
                }
            }
        } finally {
            // Leave isDraggingState true until activeJob snaps angleAnim so draw phase stays seamless.
        }

        val releaseVelocity = if (wasCancelled) 0f else velocityTracker.calculateVelocity().coerceIn(-MAX_FLING_DEG_PER_SEC, MAX_FLING_DEG_PER_SEC)
        val finalDragVisualAngle = dragAngleState.floatValue
        activeJob = scope.launch {
            try {
                angleAnim.snapTo(finalDragVisualAngle)
                isDraggingState.value = false
                runDialFlingAndSnap(
                    angleAnim = angleAnim,
                    releaseVelocity = releaseVelocity,
                    rawUnwrapped = rawUnwrapped,
                    wasCancelled = wasCancelled,
                    initialReportedMinutes = lastReportedMinutes,
                    minMinutes = minMinutes,
                    maxMinutes = maxMinutes,
                    presets = presets,
                    reducedMotion = reducedMotion,
                    onDetentPreview = onDetentPreview,
                    onCommitMinutes = onCommitMinutes,
                    feedback = feedback,
                    composeHaptic = composeHaptic,
                    view = view
                )
            } finally {
                isGestureDrivingState.value = false
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.handleCenterDiscTouch(
    pointerId: PointerId,
    downPos: Offset,
    touchSlop: Float,
    onCenterTap: (() -> Unit)?
) {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointerId } ?: return
        if ((change.position - downPos).getDistance() > touchSlop) return
        if (change.changedToUpIgnoreConsumed()) {
            change.consume()
            onCenterTap?.invoke()
            return
        }
        if (!change.pressed) return
    }
}

private inline fun computeRubberBandVisual(
    rawUnwrapped: Float,
    minAngleDeg: Float,
    maxAngleDeg: Float,
    alreadyBumped: Boolean,
    onBoundaryBump: () -> Unit,
    onInsideBounds: () -> Unit
): Float = when {
    rawUnwrapped < minAngleDeg -> {
        val excess = rawUnwrapped - minAngleDeg
        if (!alreadyBumped && excess < -3f) onBoundaryBump()
        minAngleDeg + DialDetentPolicy.rubberBandOverscroll(excess)
    }
    rawUnwrapped > maxAngleDeg -> {
        val excess = rawUnwrapped - maxAngleDeg
        if (!alreadyBumped && excess > 3f) onBoundaryBump()
        maxAngleDeg + DialDetentPolicy.rubberBandOverscroll(excess)
    }
    else -> {
        onInsideBounds()
        rawUnwrapped
    }
}
