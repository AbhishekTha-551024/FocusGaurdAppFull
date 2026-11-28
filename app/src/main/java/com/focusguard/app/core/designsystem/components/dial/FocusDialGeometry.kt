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
