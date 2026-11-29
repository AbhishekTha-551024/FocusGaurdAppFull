package com.focusguard.app.ui.components

import android.content.Context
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
class AccessibilityPermissionState(
    private val context: Context,
    private val onAfterRefresh: () -> Unit = {}
) {
    var isAccessibilityEnabled by mutableStateOf(false)
        private set
    fun refresh() {
        isAccessibilityEnabled = AccessibilityStatusChecker.isAccessibilityConfiguredInSettings(context)
        onAfterRefresh()
    }
}

/**
 * Tracks Accessibility Service state and refreshes automatically
 * on first composition and every ON_RESUME lifecycle event.
 */
@Composable
fun rememberAccessibilityPermissionState(
    context: Context,
    onAfterRefresh: () -> Unit = {}
): AccessibilityPermissionState {
    val state = remember(context) {
        AccessibilityPermissionState(context, onAfterRefresh)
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
