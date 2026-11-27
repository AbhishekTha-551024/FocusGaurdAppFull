package com.focusguard.app.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusguard.app.utils.AccessibilityStatusChecker

@Stable
class AccessibilityAndOverlayPermissionState(
    private val context: Context,
    private val onAfterRefresh: () -> Unit = {}
) {
    var isAccessibilityEnabled by mutableStateOf(false)
        private set
    var isOverlayGranted by mutableStateOf(false)
        private set

    fun refresh() {
        isAccessibilityEnabled = AccessibilityStatusChecker.isAccessibilityConfiguredInSettings(context)
        isOverlayGranted = Settings.canDrawOverlays(context)
        onAfterRefresh()
    }
}

/**
 * Tracks Accessibility Service + Draw Overlays permission state and refreshes automatically
 * on first composition and every ON_RESUME lifecycle event.
 */
@Composable
fun rememberOverlayAndAccessibilityPermissionState(
    context: Context,
    onAfterRefresh: () -> Unit = {}
): AccessibilityAndOverlayPermissionState {
    val state = remember(context) {
        AccessibilityAndOverlayPermissionState(context, onAfterRefresh)
    }
    LaunchedEffect(state) { state.refresh() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, state) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return state
}
