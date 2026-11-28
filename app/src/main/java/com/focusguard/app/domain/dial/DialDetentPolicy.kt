package com.focusguard.app.domain.dial

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure Kotlin tactile detent, wraparound, and preset-magnetism policy for [FocusDial].
 * One full revolution represents 60 minutes; dragging clockwise past 12 o'clock advances
 * smoothly into subsequent hours (e.g. 59 -> 60 -> 61) without jumping.
 */
object DialDetentPolicy {
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 720
    const val MINUTES_PER_REVOLUTION = 60
    const val DEGREES_PER_MINUTE = 360f / MINUTES_PER_REVOLUTION

    val QUICK_PRESETS = listOf(15, 25, 45, 60, 90)
    const val MAGNETIC_VELOCITY_THRESHOLD_DEG_PER_SEC = 220f

    fun isMajorDetent(minutes: Int): Boolean = minutes > 0 && (minutes % 5 == 0)

    /** Shortest signed delta between two clockwise dial angles in [-180, 180]. */
    fun shortestAngleDelta(previousAngleDeg: Float, currentAngleDeg: Float): Float {
        var delta = (currentAngleDeg - previousAngleDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }

    /**
     * Converts an angular drag step into updated total minutes with boundary clamping.
     * [remainderDeg] preserves sub-minute drag motion between pointer samples.
     */
    fun applyAngleStep(
        currentTotalMinutes: Int,
        angleDeltaDeg: Float,
        remainderDeg: Float,
        minMinutes: Int = MIN_MINUTES,
        maxMinutes: Int = MAX_MINUTES
    ): Pair<Int, Float> {
        val combined = remainderDeg + angleDeltaDeg
        val stepMinutes = (combined / DEGREES_PER_MINUTE).roundToInt()
        val nextRemainder = combined - stepMinutes * DEGREES_PER_MINUTE
        val clamped = (currentTotalMinutes + stepMinutes).coerceIn(minMinutes, maxMinutes)
        val finalRemainder = if (clamped == minMinutes && stepMinutes < 0 || clamped == maxMinutes && stepMinutes > 0) {
            0f
        } else {
            nextRemainder
        }
        return clamped to finalRemainder
    }

    /**
     * Softly snaps onto landmark presets (15, 25, 45, 60, 90) when dragging slowly.
     */
    fun applyPresetMagnetism(
        rawMinutes: Int,
        angularVelocityDegPerSec: Float,
        presets: List<Int> = QUICK_PRESETS
    ): Int {
        if (abs(angularVelocityDegPerSec) >= MAGNETIC_VELOCITY_THRESHOLD_DEG_PER_SEC) {
            return rawMinutes
        }
        val nearest = presets.minByOrNull { abs(it - rawMinutes) } ?: return rawMinutes
        return if (abs(nearest - rawMinutes) <= 1) nearest else rawMinutes
    }

    /**
     * Suggests a sensible default duration by local time of day when no active session exists.
     */
    fun suggestDefaultMinutes(hourOfDay: Int, previousSessionMinutes: Int?): Int {
        if (previousSessionMinutes != null && previousSessionMinutes in MIN_MINUTES..MAX_MINUTES) {
            return previousSessionMinutes
        }
        return when (hourOfDay) {
            in 5..11 -> 45
            in 12..17 -> 25
            else -> 25
        }
    }
}
