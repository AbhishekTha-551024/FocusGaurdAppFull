package com.focusguard.app.overlay.manager

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import com.focusguard.app.BuildConfig
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.focusguard.app.overlay.mindful.MindfulBreathingContent
import com.focusguard.app.overlay.standard.BlockOverlayContent
import com.focusguard.app.ui.theme.FocusGuardTheme
import com.focusguard.app.utils.ServiceLifecycleOwner
import kotlinx.coroutines.flow.StateFlow

/**
 * Stateless UI construction and window chrome helpers extracted from [BlockOverlayManager]
 * so the window-manager orchestrator stays compact and strictly focused on session lifecycle.
 */
internal object OverlayWindowHelper {

    fun createComposeOverlayView(
        service: Context,
        lifecycleOwner: ServiceLifecycleOwner,
        content: @Composable () -> Unit
    ): ComposeView = ComposeView(service).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(lifecycleOwner))
        setViewTreeLifecycleOwner(lifecycleOwner)
        setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        setContent { FocusGuardTheme { content() } }
    }

    fun buildStandardOverlayContent(
        stateFlow: StateFlow<ActiveBlockOverlayState?>,
        wallpaperBitmapProvider: () -> Bitmap?,
        presetIdProvider: () -> Int,
        dimAlphaProvider: () -> Float,
        onDismiss: () -> Unit,
        onGoBack: () -> Unit
    ): @Composable () -> Unit = {
        val activeState by stateFlow.collectAsState()
        activeState?.let { state ->
            BlockOverlayContent(
                activeState = state,
                wallpaperBitmap = wallpaperBitmapProvider(),
                presetId = presetIdProvider(),
                dimAlpha = dimAlphaProvider(),
                onDismiss = onDismiss,
                onGoBack = onGoBack
            )
        }
    }

    fun buildMindfulOverlayView(
        service: Context,
        lifecycleOwner: ServiceLifecycleOwner,
        isCurrentSession: () -> Boolean,
        tryMarkDismissed: () -> Boolean,
        packageName: String,
        appName: String,
        breathingDurationSeconds: Int,
        isReturning: Boolean,
        minutesSinceLastSession: Int,
        todayOpenCount: Int,
        onDismissForContinue: () -> Unit,
        onDismissForWalkAway: () -> Unit,
        onAllowanceGranted: (durationMinutes: Int, intentText: String, category: String) -> Unit,
        onWalkAway: () -> Unit
    ): ComposeView = createComposeOverlayView(
        service = service,
        lifecycleOwner = lifecycleOwner,
        content = {
            MindfulBreathingContent(
                packageName = packageName,
                appName = appName,
                breathingDurationSeconds = breathingDurationSeconds,
                isReturning = isReturning,
                minutesSinceLastSession = minutesSinceLastSession,
                todayOpenCount = todayOpenCount,
                onContinueWithAllowance = { mins, intentText, cat ->
                    if (!isCurrentSession() || !tryMarkDismissed()) return@MindfulBreathingContent
                    onDismissForContinue()
                    onAllowanceGranted(mins, intentText, cat)
                },
                onWalkAway = {
                    if (!isCurrentSession() || !tryMarkDismissed()) return@MindfulBreathingContent
                    onDismissForWalkAway()
                    onWalkAway()
                }
            )
        }
    )

    fun configureOverlayView(view: View, allowHomeKey: Boolean) {
        applyImmersiveMode(view)
        @Suppress("DEPRECATION")
        view.setOnSystemUiVisibilityChangeListener { visibility ->
            if ((visibility and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION) == 0 ||
                (visibility and View.SYSTEM_UI_FLAG_FULLSCREEN) == 0
            ) {
                applyImmersiveMode(view)
            }
        }
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.requestFocus()
        view.setOnKeyListener { _, keyCode, _ ->
            when {
                keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_APP_SWITCH -> true
                keyCode == KeyEvent.KEYCODE_HOME -> !allowHomeKey
                else -> false
            }
        }
    }

    fun applyImmersiveMode(view: View) {
        view.fitsSystemWindows = false
        @Suppress("DEPRECATION")
        view.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.windowInsetsController?.let { controller ->
                controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsets.Type.navigationBars() or WindowInsets.Type.statusBars())
            }
        }
    }

    fun createOverlayLayoutParams(): WindowManager.LayoutParams {
        val secureFlag = if (!BuildConfig.DEBUG) WindowManager.LayoutParams.FLAG_SECURE else 0
        return WindowManager.LayoutParams().apply {
            type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            format = PixelFormat.TRANSLUCENT
            @Suppress("DEPRECATION")
            flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                secureFlag
            width = WindowManager.LayoutParams.MATCH_PARENT
            height = WindowManager.LayoutParams.MATCH_PARENT
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    fun removeViewSafely(windowManager: android.view.WindowManager?, view: View, callerReason: String, sessionId: Long, tag: String) {
        try {
            windowManager?.removeViewImmediate(view)
            Log.i(tag, "Overlay removed immediately (caller=$callerReason session=$sessionId).")
        } catch (_: Exception) {
            try {
                windowManager?.removeView(view)
            } catch (e2: Exception) {
                Log.w(tag, "Error removing overlay view: ${e2.message} (caller=$callerReason)")
            }
        }
    }

    fun sendToHome(context: Context, tag: String) {
        try {
            val handledGlobally = (context as? com.focusguard.app.service.FocusGuardAccessibilityService)
                ?.sendGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) == true
            if (!handledGlobally) {
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                context.startActivity(homeIntent)
            }
            Log.i(tag, "Sent user to Home screen after overlay time ended.")
        } catch (e: Exception) {
            Log.e(tag, "Failed to send to Home screen: ${e.message}", e)
        }
    }
}
