package com.focusguard.app.core.designsystem.motion

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Shared animation timings, spring curves, and OS reduced-motion detection.
 */
object FocusMotion {
    const val FAST_MS = 140
    const val MEDIUM_MS = 260
    const val EMPHASIS_MS = 380
    const val SPLASH_TOTAL_MAX_MS = 1100

    val EaseOutQuint = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun <T> tactileSpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> snapSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}
