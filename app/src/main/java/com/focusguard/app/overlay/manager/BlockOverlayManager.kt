package com.focusguard.app.overlay.manager

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import com.focusguard.app.domain.policy.MindfulTimingPolicy
import com.focusguard.app.domain.presenter.BlockReasonPresenter
import com.focusguard.app.feature.settings.data.repository.DistractionFeedRepositoryImpl
import com.focusguard.app.feature.settings.data.repository.OverlaySettingsRepositoryImpl
import com.focusguard.app.overlay.wallpaper.OverlayWallpaperManager
import com.focusguard.app.service.FocusGuardAccessibilityService
import com.focusguard.app.service.utils.DebugTraceLog
import com.focusguard.app.utils.ServiceLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FGBlockOverlay"

@Singleton
class BlockOverlayManager @Inject constructor(
    private val wallpaperManager: OverlayWallpaperManager,
    private val distractionFeedRepository: DistractionFeedRepositoryImpl,
    private val overlaySettingsRepository: OverlaySettingsRepositoryImpl
) {
    private val presenter = BlockReasonPresenter()
    private val revisionGen = AtomicLong(0L)
    private val attachFailureCounter = AtomicLong(0L)
    private val _activeOverlayState = MutableStateFlow<ActiveBlockOverlayState?>(null)
    val activeOverlayState = _activeOverlayState.asStateFlow()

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
    }
    fun clearServiceContext() {
        dismissOverlay()
        serviceRef = null
        windowManager = null
    }

    fun showOverlay(request: BlockOverlayRequest) {
        val audit = request.reason.safeAuditSummary()
        Log.i(TAG, "showOverlay called: $audit duration=${request.durationSeconds}s hold=${request.holdUntilForegroundChanges} showing=$_isShowing")
        DebugTraceLog.d("Overlay.showOverlay $audit isShowing=$_isShowing")
        val task = Runnable { showOverlayInternal(request) }
        if (Looper.myLooper() == Looper.getMainLooper()) task.run() else mainHandler.post(task)
    }

    private fun showOverlayInternal(request: BlockOverlayRequest) {
        val service = serviceRef?.get() ?: run {
            DebugTraceLog.d("Overlay.showOverlayInternal ABORT serviceRef=null")
            return
        }

        val action = OverlayUpdatePolicy.decide(
            isShowing = _isShowing,
            currentReason = _activeOverlayState.value?.request?.reason,
            incomingReason = request.reason
        )
        if (action == OverlayUpdateAction.IGNORE_SAME_REASON) {
            DebugTraceLog.d("Overlay.ignoreRepeat ${request.reason.safeAuditSummary()}")
            return
        }

        val appearance = overlaySettingsRepository.getOverlayAppearance().copy(presetId = currentPresetId, dimAlpha = currentDimAlpha)
        val model = presenter.present(
            reason = request.reason,
            showExactMatchedWord = distractionFeedRepository.isFastShowExactMatchedWordEnabled(),
            appearance = appearance
        )
        val newHoldPkg = if (request.holdUntilForegroundChanges) {
            request.reason.sourceApp?.packageName?.takeIf { it.isNotBlank() }?.lowercase()
        } else null
        val newState = ActiveBlockOverlayState(revisionGen.incrementAndGet(), request, model)

        val liveSession = activeSession
        if (action == OverlayUpdateAction.UPDATE_IN_PLACE && liveSession != null && liveSession.onMindfulExit == null && sessionTracker.isCurrent(liveSession.id) && liveSession.view != null) {
            DebugTraceLog.d("Overlay.updateInPlace rev=${newState.revision} ${request.reason.safeAuditSummary()}")
            liveSession.safetyTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            liveSession.safetyTimeoutRunnable = null
            liveSession.holdPackage = newHoldPkg
            liveSession.sendHomeOnDismiss = request.sendHomeOnDismiss
            liveSession.onDismissedCallback = request.onDismissed
            _holdPackage = newHoldPkg
            _activeOverlayState.value = newState
            if (newHoldPkg != null) holdWatcher.start() else holdWatcher.stop()
            scheduleSafetyTimeoutIfTransient(service, liveSession, newHoldPkg, request.durationSeconds)
            request.onAttached()
            return
        }

        dismissInternal("showOverlay_prepare")
        _activeOverlayState.value = newState
        val session = beginNewSession(newHoldPkg, request.sendHomeOnDismiss, request.onDismissed)
        val composeView = OverlayWindowHelper.createComposeOverlayView(
            service = service,
            lifecycleOwner = session.lifecycleOwner,
            content = OverlayWindowHelper.buildStandardOverlayContent(
                stateFlow = activeOverlayState,
                wallpaperSnapshotFlow = wallpaperManager.wallpaperSnapshot,
                presetIdProvider = { currentPresetId },
                dimAlphaProvider = { currentDimAlpha },
                onDismiss = { finishSessionDismiss(service, session, "compose_onDismiss") }
            )
        )
        session.view = composeView
        attachOverlay(service, session, composeView, allowHomeKey = newHoldPkg != null, onAttached = request.onAttached)
        _holdPackage = if (_isShowing && sessionTracker.isCurrent(session.id)) newHoldPkg else null
        if (_holdPackage != null) holdWatcher.start()
        scheduleSafetyTimeoutIfTransient(service, session, newHoldPkg, request.durationSeconds)
    }
    private fun finishSessionDismiss(
        service: AccessibilityService,
        session: OverlayMountSession,
        caller: String
    ) {
        if (!sessionTracker.isCurrent(session.id) || !session.tryMarkDismissed()) return
        val wasHeld = session.holdPackage != null
        val sendHome = session.sendHomeOnDismiss
        val reason = _activeOverlayState.value?.request?.reason
        val onDismissed = session.onDismissedCallback
        dismissInternal(caller)
        if (reason?.shouldSendHomeOnOverlayDismiss(sendHome, wasHeld) == true) {
            OverlayWindowHelper.sendToHome(service, TAG)
        }
        onDismissed()
    }
    private fun scheduleSafetyTimeoutIfTransient(
        service: AccessibilityService,
        session: OverlayMountSession,
        holdPkg: String?,
        durationSeconds: Int
    ) {
        if (holdPkg == null && _isShowing && sessionTracker.isCurrent(session.id)) {
            val maxWaitMs = ((durationSeconds + 5) * 1000L).coerceIn(10_000L, 60_000L)
            scheduleSafetyTimeout(session, maxWaitMs) {
                if (session.sendHomeOnDismiss) OverlayWindowHelper.sendToHome(service, TAG)
                session.onDismissedCallback()
            }
        }
    }

    fun showMindfulPauseOverlay(
        packageName: String,
        appName: String,
        breathingDurationSeconds: Int,
        onAllowanceGranted: (Int) -> Unit,
        onWalkAway: () -> Unit
    ) {
        val task = Runnable {
            val service = serviceRef?.get() ?: return@Runnable
            dismissInternal("showMindful_prepare")
            val session = beginNewSession(holdPackage = packageName, sendHomeOnDismiss = false, onDismissed = {})
            val deadline = MindfulTimingPolicy.breathDeadline(SystemClock.elapsedRealtime(), breathingDurationSeconds)
            fun finish(reason: String, action: () -> Unit) {
                if (sessionTracker.isCurrent(session.id) && session.tryMarkDismissed()) {
                    dismissInternal(reason)
                    action()
                }
            }
            val walkAway = { finish("mindful_walkaway", onWalkAway) }
            session.onMindfulExit = walkAway
            val view = OverlayWindowHelper.buildMindfulOverlayView(
                service, session.lifecycleOwner, appName, breathingDurationSeconds, deadline,
                onContinue = { minutes ->
                    if (MindfulTimingPolicy.canGrantSession(deadline, SystemClock.elapsedRealtime(), minutes) &&
                        ActiveWindowProbe.isPackageInForeground(service, packageName)
                    ) finish("mindful_continue") { onAllowanceGranted(minutes) }
                },
                onWalkAway = walkAway
            )
            session.view = view
            attachOverlay(service, session, view, allowHomeKey = true) {
                OverlayWindowHelper.registerMindfulBackCallback(view, walkAway)
            }
            if (_isShowing && sessionTracker.isCurrent(session.id)) {
                _holdPackage = packageName
                holdWatcher.start()
                scheduleSafetyTimeout(session, MindfulTimingPolicy.watchdogMillis(breathingDurationSeconds), onWalkAway)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) task.run() else mainHandler.post(task)
    }

    fun handleMindfulExitKey(event: KeyEvent): Boolean {
        val exit = activeSession?.onMindfulExit ?: return false
        if (event.keyCode != KeyEvent.KEYCODE_BACK && event.keyCode != KeyEvent.KEYCODE_HOME) return false
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) mainHandler.post { exit() }
        return true
    }
    private fun beginNewSession(
        holdPackage: String?,
        sendHomeOnDismiss: Boolean,
        onDismissed: () -> Unit
    ): OverlayMountSession {
        val session = OverlayMountSession(sessionTracker.beginSession(), holdPackage, sendHomeOnDismiss, ServiceLifecycleOwner(), onDismissed)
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
        val params = OverlayWindowHelper.createOverlayLayoutParams()
        OverlayWindowHelper.configureOverlayView(view, allowHomeKey, session.onMindfulExit)
        try {
            wm.addView(view, params)
            _isShowing = true
            DebugTraceLog.d("Overlay.addView SUCCESS hash=${view.hashCode()}")
            view.post {
                if (!sessionTracker.isCurrent(session.id) || !session.tryMarkAttached()) {
                    DebugTraceLog.d("Overlay.onAttached IGNORED stale session=${session.id}")
                    return@post
                }
                OverlayWindowHelper.applyImmersiveMode(view)
                DebugTraceLog.d("Overlay.onAttached isAttached=${view.isAttachedToWindow}")
                onAttached()
            }
        } catch (e: Exception) {
            val failures = attachFailureCounter.incrementAndGet()
            Log.e(TAG, "Overlay.addView FAILED (#$failures) ${e.javaClass.simpleName}: ${e.message}")
            DebugTraceLog.d("Overlay.addView FAILED #$failures ${e.javaClass.simpleName}: ${e.message}")
            dismissInternal("exception_${e.javaClass.simpleName}")
            OverlayWindowHelper.sendToHome(service, TAG)
        }
    }
    fun attachFailureCount(): Long = attachFailureCounter.get()
    fun releaseHeldShieldIfForegroundLeft(): Boolean = holdWatcher.releaseHeldShieldIfForegroundLeft()
    fun dismissOverlay() {
        if (Looper.myLooper() == Looper.getMainLooper()) dismissInternal("dismissOverlay_direct")
        else mainHandler.post { dismissInternal("dismissOverlay_posted") }
    }
    private fun dismissInternal(callerReason: String = "unknown") {
        DebugTraceLog.d("Overlay.dismissInternal caller=$callerReason wasShowing=$_isShowing")
        holdWatcher.stop()
        _activeOverlayState.value = null
        val session = activeSession
        activeSession = null
        sessionTracker.clearAll()
        if (session != null) {
            session.safetyTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            session.safetyTimeoutRunnable = null
            session.onDismissedCallback = {}
            session.disposeViewAndStopLifecycle { view ->
                OverlayWindowHelper.removeViewSafely(windowManager, view, callerReason, session.id, TAG)
            }
        }
        _isShowing = false
        _holdPackage = null
    }
}
