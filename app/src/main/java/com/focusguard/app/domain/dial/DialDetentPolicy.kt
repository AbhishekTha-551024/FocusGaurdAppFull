package com.focusguard.app.domain.dial

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Pure Kotlin tactile detent, continuous unwrapped angle mapping, rubber-band overscroll,
 * and preset-magnetism policy for [FocusDial].
 * One full revolution represents 60 minutes; dragging clockwise past 12 o'clock advances
 * smoothly into subsequent hours (e.g. 59 -> 60 -> 61) without jumping.
 */
object DialDetentPolicy {
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 720
    const val MINUTES_PER_REVOLUTION = 60
    const val DEGREES_PER_MINUTE = 360f / MINUTES_PER_REVOLUTION
    const val MAX_OVERSCROLL_DEG = 18f

    val QUICK_PRESETS = listOf(15, 25, 45, 60, 90)
    val QUICK_HOURS = listOf(0, 1, 2, 3, 4, 6, 8, 12)

    fun withHours(
        referenceMinutes: Int,
        hours: Int,
        minMinutes: Int = MIN_MINUTES,
        maxMinutes: Int = MAX_MINUTES
    ): Int {
        val minutePart = referenceMinutes.coerceIn(minMinutes, maxMinutes) % MINUTES_PER_REVOLUTION
        val safeHours = hours.coerceIn(0, maxMinutes / MINUTES_PER_REVOLUTION)
        return (safeHours * MINUTES_PER_REVOLUTION + minutePart).coerceIn(minMinutes, maxMinutes)
    }

    const val MAGNETIC_VELOCITY_THRESHOLD_DEG_PER_SEC = 220f
    const val FLING_VELOCITY_THRESHOLD_DEG_PER_SEC = 90f

    fun isMajorDetent(minutes: Int): Boolean = minutes > 0 && (minutes % 5 == 0)

    /** Converts total minutes to unwrapped clockwise degrees (1 min = 6°, 60 min = 360°, 61 min = 366°). */
    fun minutesToAngleDeg(minutes: Int): Float = minutes * DEGREES_PER_MINUTE

    /** Clamps an unwrapped angle to the valid [minMinutes, maxMinutes] degree span. */
    fun clampUnwrappedAngle(
        angleDeg: Float,
        minMinutes: Int = MIN_MINUTES,
        maxMinutes: Int = MAX_MINUTES
    ): Float = angleDeg.coerceIn(minutesToAngleDeg(minMinutes), minutesToAngleDeg(maxMinutes))

    /** Maps an unwrapped dial angle to the nearest discrete minute detent within bounds. */
    fun angleToNearestMinute(
        unwrappedAngleDeg: Float,
        minMinutes: Int = MIN_MINUTES,
        maxMinutes: Int = MAX_MINUTES
    ): Int = (unwrappedAngleDeg / DEGREES_PER_MINUTE).roundToInt().coerceIn(minMinutes, maxMinutes)

    /**
     * Asymptotic rubber-band curve for drag overscroll past [minMinutes] or [maxMinutes].
     * Preserves sign of [excessDeg] while asymptotically capping deflection at [maxOverscrollDeg].
     */
    fun rubberBandOverscroll(
        excessDeg: Float,
        maxOverscrollDeg: Float = MAX_OVERSCROLL_DEG
    ): Float {
        if (excessDeg == 0f || maxOverscrollDeg <= 0f) return 0f
        val magnitude = abs(excessDeg)
        val damped = maxOverscrollDeg * (magnitude / (magnitude + maxOverscrollDeg * 2f))
        return damped * sign(excessDeg)
    }

    /**
     * Resolves a ring tap angle in [0, 360) into a target minute in the active hour ring,
     * preserving multi-hour context and avoiding jumps near 12 o'clock.
     */
    fun resolveTapTargetMinutes(
        tapAngleDeg: Float,
        currentMinutes: Int,
        minMinutes: Int = MIN_MINUTES,
        maxMinutes: Int = MAX_MINUTES
    ): Int {
        val normalized = ((tapAngleDeg % 360f) + 360f) % 360f
        val rawInHour = (normalized / DEGREES_PER_MINUTE).roundToInt()
        val clampedCurrent = currentMinutes.coerceIn(minMinutes, maxMinutes)
        val atHourBoundary = clampedCurrent % MINUTES_PER_REVOLUTION == 0
        val tappedTop = rawInHour == 0 || rawInHour == MINUTES_PER_REVOLUTION
        if (atHourBoundary && tappedTop) return clampedCurrent

        val hourOffset = (clampedCurrent / MINUTES_PER_REVOLUTION) * MINUTES_PER_REVOLUTION
        val tappedMinute = if (tappedTop) MINUTES_PER_REVOLUTION else rawInHour
        return (hourOffset + tappedMinute).coerceIn(minMinutes, maxMinutes)
    }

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
