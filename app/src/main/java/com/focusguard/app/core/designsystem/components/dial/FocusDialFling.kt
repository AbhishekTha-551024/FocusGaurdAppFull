package com.focusguard.app.core.designsystem.components.dial

import android.util.Log
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.snap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.focusguard.app.BuildConfig
import com.focusguard.app.core.designsystem.feedback.FocusFeedbackController
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.domain.dial.DialDetentPolicy
import kotlin.math.abs

private const val DIAL_LOG_TAG = "FG:Dial"

internal suspend fun runDialFlingAndSnap(
    angleAnim: Animatable<Float, AnimationVector1D>,
    releaseVelocity: Float,
    rawUnwrapped: Float,
    wasCancelled: Boolean,
    initialReportedMinutes: Int,
    minMinutes: Int,
    maxMinutes: Int,
    presets: List<Int>,
    reducedMotion: Boolean,
    onDetentPreview: (Int) -> Unit,
    onCommitMinutes: (Int) -> Unit,
    feedback: FocusFeedbackController?,
    composeHaptic: HapticFeedback,
    view: View
) {
    val minAngleDeg = DialDetentPolicy.minutesToAngleDeg(minMinutes)
    val maxAngleDeg = DialDetentPolicy.minutesToAngleDeg(maxMinutes)
    var lastReportedMinutes = initialReportedMinutes

    if (!wasCancelled && rawUnwrapped in minAngleDeg..maxAngleDeg &&
        !reducedMotion && abs(releaseVelocity) >= DialDetentPolicy.FLING_VELOCITY_THRESHOLD_DEG_PER_SEC
    ) {
        var hitBoundaryDuringFling = false
        angleAnim.updateBounds(lowerBound = minAngleDeg, upperBound = maxAngleDeg)
        try {
            angleAnim.animateDecay(
                initialVelocity = releaseVelocity,
                animationSpec = FocusMotion.dialFlingDecay()
            ) {
                val clamped = value.coerceIn(minAngleDeg, maxAngleDeg)
                val mins = DialDetentPolicy.angleToNearestMinute(clamped, minMinutes, maxMinutes)
                if (mins != lastReportedMinutes) {
                    val detentNanos = System.nanoTime()
                    lastReportedMinutes = mins
                    onDetentPreview(mins)
                    emitDetentFeedback(mins, detentNanos, feedback, composeHaptic, view)
                }
                if ((value <= minAngleDeg && velocity < 0f) || (value >= maxAngleDeg && velocity > 0f)) {
                    hitBoundaryDuringFling = true
                }
            }
        } finally {
            angleAnim.updateBounds(lowerBound = null, upperBound = null)
        }
        if (hitBoundaryDuringFling) {
            feedback?.onBoundaryBump(view)
        }
    }

    val settledBase = DialDetentPolicy.angleToNearestMinute(
        angleAnim.value.coerceIn(minAngleDeg, maxAngleDeg),
        minMinutes,
        maxMinutes
    )
    val finalMinutes = if (wasCancelled) {
        lastReportedMinutes
    } else {
        DialDetentPolicy.applyPresetMagnetism(settledBase, 0f, presets).coerceIn(minMinutes, maxMinutes)
    }
    if (finalMinutes != lastReportedMinutes) {
        emitTargetFeedback(finalMinutes, presets, feedback, composeHaptic, view)
    }
    onCommitMinutes(finalMinutes)
    val targetAngle = DialDetentPolicy.minutesToAngleDeg(finalMinutes)
    angleAnim.animateTo(
        targetValue = targetAngle,
        animationSpec = if (reducedMotion) snap() else FocusMotion.dialSnapSpring()
    )
}

internal fun emitDetentFeedback(
    minutes: Int,
    detentNanos: Long,
    feedback: FocusFeedbackController?,
    composeHaptic: HapticFeedback,
    view: View
) {
    val major = DialDetentPolicy.isMajorDetent(minutes)
    if (feedback != null) {
        feedback.onDialDetent(major, view, detentNanos)
    } else {
        composeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    if (BuildConfig.DEBUG || Log.isLoggable(DIAL_LOG_TAG, Log.DEBUG)) {
        val elapsedMs = (System.nanoTime() - detentNanos) / 1_000_000f
        Log.d(DIAL_LOG_TAG, "detent=$minutes major=$major dispatchMs=$elapsedMs")
    }
}

internal fun emitTargetFeedback(
    minutes: Int,
    presets: List<Int>,
    feedback: FocusFeedbackController?,
    composeHaptic: HapticFeedback,
    view: View
) {
    if (feedback == null) {
        composeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        return
    }
    if (minutes in presets) {
        feedback.onPresetSnap(view)
    } else {
        feedback.onDialDetent(DialDetentPolicy.isMajorDetent(minutes), view)
    }
}
