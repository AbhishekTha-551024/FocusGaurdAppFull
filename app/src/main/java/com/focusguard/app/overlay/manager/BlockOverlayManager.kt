package com.focusguard.app.overlay.manager

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.focusguard.app.overlay.wallpaper.OverlayWallpaperManager
import com.focusguard.app.service.utils.DebugTraceLog
import com.focusguard.app.utils.ServiceLifecycleOwner
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FGBlockOverlay"

@Singleton
class BlockOverlayManager @Inject constructor(
    private val wallpaperManager: OverlayWallpaperManager
) {
    private var serviceRef: WeakReference<AccessibilityService>? = null
    private var windowManager: WindowManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionTracker = OverlaySessionTracker()

    @Volatile
    private var activeSession: OverlayMountSession? = null

    @Volatile
    private var _isShowing = false
    val isOverlayShowing: Boolean get() = _isShowing

    @Volatile
    private var _holdPackage: String? = null
    val holdPackage: String? get() = _holdPackage

    private val holdWatcher = OverlayHoldWatcher(
        mainHandler = mainHandler,
        serviceProvider = { serviceRef },
        isOverlayShowingProvider = { _isShowing },
        holdPackageProvider = { _holdPackage },
        onReleaseHeldShield = { dismissInternal("hold_foreground_changed") }
    )

    var currentPresetId: Int = 0
    var currentDimAlpha: Float = 0.55f

    fun setServiceContext(service: AccessibilityService) {
        serviceRef = WeakReference(service)
        windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        Log.d(TAG, "AccessibilityService context attached to BlockOverlayManager.")
    }

    fun clearServiceContext() {
        dismissOverlay()
        serviceRef = null
        windowManager = null
    }

    fun showOverlay(
        durationSeconds: Int = 5,
        blockType: OverlayBlockType = OverlayBlockType.UNINSTALL_ATTEMPT,
        targetName: String = "FocusGuard Protection",
        sourcePackage: String? = null,
        description: String? = null,
        customMessage: String? = null,
        sendHomeOnDismiss: Boolean = true,
        holdUntilForegroundChanges: Boolean = false,
        onAttached: () -> Unit = {},
        onDismissed: () -> Unit = {}
    ) {
        Log.i(TAG, "showOverlay called: type=$blockType target=$targetName pkg=$sourcePackage duration=${durationSeconds}s hold=$holdUntilForegroundChanges isAlreadyShowing=$_isShowing")
        DebugTraceLog.d("Overlay.showOverlay type=$blockType pkg=$sourcePackage isShowing=$_isShowing")
        val task = {
            showOverlayInternal(
                durationSeconds, blockType, targetName, sourcePackage,
                description, customMessage, sendHomeOnDismiss, holdUntilForegroundChanges,
                onAttached, onDismissed
            )
        }
        if (Looper.myLooper() == Looper.getMainLooper()) task() else mainHandler.post(task)
    }

    private fun showOverlayInternal(
        durationSeconds: Int,
        blockType: OverlayBlockType,
        targetName: String,
        sourcePackage: String?,
        description: String?,
        customMessage: String?,
        sendHomeOnDismiss: Boolean,
        holdUntilForegroundChanges: Boolean,
        onAttached: () -> Unit,
        onDismissed: () -> Unit
    ) {
        val service = serviceRef?.get() ?: run {
            DebugTraceLog.d("Overlay.showOverlayInternal ABORT serviceRef=null")
            Log.e(TAG, "Cannot show overlay: AccessibilityService context is null.")
            return
        }
        dismissInternal("showOverlay_prepare")

        val holdPackage = if (holdUntilForegroundChanges && !sourcePackage.isNullOrBlank()) sourcePackage.lowercase() else null
        val session = beginNewSession(holdPackage, sendHomeOnDismiss)
        val composeView = OverlayWindowHelper.createComposeOverlayView(
            service = service,
            lifecycleOwner = session.lifecycleOwner,
            content = OverlayWindowHelper.buildStandardOverlayContent(
                durationSeconds = durationSeconds,
                blockType = blockType,
                targetName = targetName,
                description = description,
                customMessage = customMessage,
                wallpaperBitmap = wallpaperManager.getBitmapOrNull(),
                presetId = currentPresetId,
                dimAlpha = currentDimAlpha,
                holdUntilForegroundChanges = holdPackage != null,
                onDismiss = {
                    if (!sessionTracker.isCurrent(session.id) || !session.tryMarkDismissed()) return@buildStandardOverlayContent
                    val wasHeld = session.holdPackage != null
                    dismissInternal("compose_onDismiss")
                    if (session.sendHomeOnDismiss || wasHeld) OverlayWindowHelper.sendToHome(service, TAG)
                    onDismissed()
                }
            )
        )
        session.view = composeView
        attachOverlay(service, session, composeView, allowHomeKey = holdPackage != null, onAttached = onAttached)
        _holdPackage = if (_isShowing && sessionTracker.isCurrent(session.id)) holdPackage else null
        if (_holdPackage != null) holdWatcher.start()

        if (holdPackage == null && _isShowing && sessionTracker.isCurrent(session.id)) {
            val maxWaitMs = ((durationSeconds + 5) * 1000L).coerceIn(10_000L, 60_000L)
            scheduleSafetyTimeout(session, maxWaitMs) {
                if (session.sendHomeOnDismiss) OverlayWindowHelper.sendToHome(service, TAG)
                onDismissed()
            }
        }
    }

    fun showMindfulPauseOverlay(
        packageName: String,
        appName: String,
        breathingDurationSeconds: Int = 6,
        isReturning: Boolean = false,
        minutesSinceLastSession: Int = 0,
        todayOpenCount: Int = 1,
        onAllowanceGranted: (durationMinutes: Int, intentText: String, category: String) -> Unit,
        onWalkAway: () -> Unit
    ) {
        val task = {
            showMindfulPauseInternal(
                packageName, appName, breathingDurationSeconds, isReturning,
                minutesSinceLastSession, todayOpenCount, onAllowanceGranted, onWalkAway
            )
        }
        if (Looper.myLooper() == Looper.getMainLooper()) task() else mainHandler.post(task)
    }

    private fun showMindfulPauseInternal(
        packageName: String,
        appName: String,
        breathingDurationSeconds: Int,
        isReturning: Boolean,
        minutesSinceLastSession: Int,
        todayOpenCount: Int,
        onAllowanceGranted: (durationMinutes: Int, intentText: String, category: String) -> Unit,
        onWalkAway: () -> Unit
    ) {
        val service = serviceRef?.get() ?: run {
            Log.e(TAG, "Cannot show mindful pause overlay: AccessibilityService context is null.")
            return
        }
        dismissInternal("showMindful_prepare")
        val session = beginNewSession(holdPackage = null, sendHomeOnDismiss = false)
        val composeView = OverlayWindowHelper.buildMindfulOverlayView(
            service = service,
            lifecycleOwner = session.lifecycleOwner,
            isCurrentSession = { sessionTracker.isCurrent(session.id) },
            tryMarkDismissed = { session.tryMarkDismissed() },
            packageName = packageName,
            appName = appName,
            breathingDurationSeconds = breathingDurationSeconds,
            isReturning = isReturning,
            minutesSinceLastSession = minutesSinceLastSession,
            todayOpenCount = todayOpenCount,
            onDismissForContinue = { dismissInternal("mindful_continue") },
            onDismissForWalkAway = { dismissInternal("mindful_walkaway") },
            onAllowanceGranted = onAllowanceGranted,
            onWalkAway = onWalkAway
        )
        session.view = composeView
        attachOverlay(service, session, composeView)
        if (_isShowing && sessionTracker.isCurrent(session.id)) scheduleSafetyTimeout(session, 180_000L, onWalkAway)
    }

    private fun beginNewSession(holdPackage: String?, sendHomeOnDismiss: Boolean): OverlayMountSession {
        val session = OverlayMountSession(sessionTracker.beginSession(), holdPackage, sendHomeOnDismiss, ServiceLifecycleOwner())
        activeSession = session
        session.startLifecycle()
        return session
    }

    private fun scheduleSafetyTimeout(session: OverlayMountSession, delayMs: Long, onTimeout: () -> Unit) {
        val runnable = Runnable {
            if (sessionTracker.isCurrent(session.id) && _isShowing && session.tryMarkDismissed()) {
                Log.w(TAG, "Safety fallback timeout triggered ($delayMs ms) -> force dismissing overlay.")
                dismissInternal("safety_timeout")
                onTimeout()
            }
        }
        session.safetyTimeoutRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun attachOverlay(
        service: Context,
        session: OverlayMountSession,
        view: View,
        allowHomeKey: Boolean = false,
        onAttached: () -> Unit = {}
    ) {
        val wm = windowManager ?: (service.getSystemService(Context.WINDOW_SERVICE) as WindowManager).also { windowManager = it }
        val params = WindowManager.LayoutParams().apply {
            type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            format = PixelFormat.TRANSLUCENT
            @Suppress("DEPRECATION")
            flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SECURE
            width = WindowManager.LayoutParams.MATCH_PARENT
            height = WindowManager.LayoutParams.MATCH_PARENT
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        OverlayWindowHelper.configureOverlayView(view, allowHomeKey)
        try {
            wm.addView(view, params)
            _isShowing = true
            DebugTraceLog.d("Overlay.addView SUCCESS hash=${view.hashCode()}")
            Log.i(TAG, "addView SUCCESS: windowType=${params.type} session=${session.id} hash=${view.hashCode()}")
            view.post {
                if (!sessionTracker.isCurrent(session.id) || !session.tryMarkAttached()) {
                    DebugTraceLog.d("Overlay.onAttached IGNORED stale session=${session.id}")
                    return@post
                }
                OverlayWindowHelper.applyImmersiveMode(view)
                DebugTraceLog.d("Overlay.onAttached isAttached=${view.isAttachedToWindow}")
                onAttached()
            }
        } catch (e: WindowManager.BadTokenException) {
            DebugTraceLog.d("Overlay.addView FAILED BadTokenException")
            dismissInternal("bad_token_exception")
        } catch (e: IllegalStateException) {
            DebugTraceLog.d("Overlay.addView FAILED IllegalStateException")
            dismissInternal("illegal_state_exception")
        } catch (e: Exception) {
            DebugTraceLog.d("Overlay.addView FAILED ${e.javaClass.simpleName}: ${e.message}")
            dismissInternal("exception_${e.javaClass.simpleName}")
        }
    }

    fun releaseHeldShieldIfForegroundLeft(): Boolean = holdWatcher.releaseHeldShieldIfForegroundLeft()

    fun dismissOverlay() {
        if (Looper.myLooper() == Looper.getMainLooper()) dismissInternal("dismissOverlay_direct")
        else mainHandler.post { dismissInternal("dismissOverlay_posted") }
    }

    private fun dismissInternal(callerReason: String = "unknown") {
        DebugTraceLog.d("Overlay.dismissInternal caller=$callerReason wasShowing=$_isShowing")
        holdWatcher.stop()
        val session = activeSession
        activeSession = null
        sessionTracker.clearAll()
        if (session != null) {
            session.safetyTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            session.safetyTimeoutRunnable = null
            session.disposeViewAndStopLifecycle { view ->
                OverlayWindowHelper.removeViewSafely(windowManager, view, callerReason, session.id, TAG)
            }
        }
        _isShowing = false
        _holdPackage = null
    }
}
