package com.focusguard.app.core.designsystem.components.dial

import androidx.compose.ui.geometry.Offset
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure geometry and formatting helpers for [FocusDial].
 */
internal object FocusDialGeometry {

    const val CENTER_DISC_VISUAL_FRACTION = 0.48f
    const val CENTER_DISC_HIT_FRACTION = 0.255f
    const val MIN_DRAG_RADIUS_FRACTION = 0.15f
    const val MAX_TABLET_DIAL_DP = 420f
    const val PHONE_WIDTH_FRACTION = 0.90f

    /** Converts touch coordinates around [center] into clockwise degrees in [0, 360) with 0 at 12 o'clock. */
    fun touchAngleClockwiseDeg(point: Offset, center: Offset): Float {
        val rad = atan2((point.y - center.y).toDouble(), (point.x - center.x).toDouble())
        var deg = Math.toDegrees(rad).toFloat() + 90f
        if (deg < 0f) deg += 360f
        return deg
    }

    /** Point on circle from clockwise degrees where 0 is 12 o'clock. */
    fun pointOnCircle(center: Offset, radiusPx: Float, clockwiseDeg: Float): Offset {
        val rad = ((clockwiseDeg - 90f) * PI / 180.0).toFloat()
        return Offset(
            x = center.x + radiusPx * cos(rad),
            y = center.y + radiusPx * sin(rad)
        )
    }

    /**
     * Splits an unwrapped clockwise angle into (completedHours, sweepAngleDeg in [0, 360])
     * without jumping at the 12 o'clock boundary (360° -> hour 0 sweep 360°, 361° -> hour 1 sweep 1°).
     */
    fun decomposeUnwrappedAngle(unwrappedDeg: Float): Pair<Int, Float> {
        val safe = unwrappedDeg.coerceAtLeast(0f)
        if (safe <= 0f) return 0 to 0f
        val completedHours = ((safe - 0.001f) / 360f).toInt().coerceAtLeast(0)
        val sweep = safe - completedHours * 360f
        return completedHours to sweep
    }

    /** Formats duration compactly for center dial readout, e.g. "0:25" or "1:30". */
    fun formatDialClock(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(1)
        val h = safe / 60
        val m = safe % 60
        return String.format(Locale.US, "%d:%02d", h, m)
    }

    /** Formats full human label like "25 min" or "1 hr 30 min". */
    fun formatDurationSummary(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(1)
        val h = safe / 60
        val m = safe % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h hr"
            else -> "$h hr $m min"
        }
    }
}
