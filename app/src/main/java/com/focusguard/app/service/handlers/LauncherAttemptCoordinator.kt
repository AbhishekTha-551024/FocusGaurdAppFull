package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.focusguard.app.BuildConfig
import com.focusguard.app.R
import com.focusguard.app.core.database.entity.EventType
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.overlay.manager.BlockOverlayManager
import com.focusguard.app.overlay.manager.OverlayBlockType
import com.focusguard.app.service.utils.DebugTraceLog
import com.focusguard.app.service.utils.GlobalActionGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:Launcher"
private const val POPUP_DISMISS_SETTLE_DELAY_MS = 80L
private const val OVERLAY_RETRY_DELAY_MS = 300L

@Singleton
class LauncherAttemptCoordinator @Inject constructor(
    private val repository: FocusGuardRepository,
    private val overlayManager: BlockOverlayManager,
    private val globalActionGate: GlobalActionGate
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val mainHandler = Handler(Looper.getMainLooper())
    private val attemptPolicy = LauncherAttemptPolicy()
    private var pendingShowRunnable: Runnable? = null
    private var pendingRetryRunnable: Runnable? = null
    private var pendingFailRunnable: Runnable? = null

    val isOverlayShowing: Boolean
        get() = overlayManager.isOverlayShowing

    val isAttaching: Boolean
        get() = attemptPolicy.isAttaching()

    fun onReturnedToIdle() {
        attemptPolicy.resetOnIdle(overlayManager.isOverlayShowing)
    }

    private fun clearPendingRunnables() {
        pendingShowRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingFailRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingShowRunnable = null
        pendingRetryRunnable = null
        pendingFailRunnable = null
    }

    fun handle(
        service: AccessibilityService,
        pkg: String,
        reason: String,
        eventTime: Long
    ) {
        val duration = repository.getFastBlockCountdownSeconds().coerceAtLeast(3)
        val customMessage = repository.getFastCustomBlockMessage().takeIf { it.isNotBlank() }
        val presetId = repository.getFastOverlayPresetId()
        val dimAlpha = repository.getFastOverlayDimAlpha()

        val generation = attemptPolicy.begin(eventTime, overlayManager.isOverlayShowing)
        if (generation == null) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "Duplicate launcher attempt skipped (ts=$eventTime)")
            }
            return
        }

        clearPendingRunnables()
        overlayManager.currentPresetId = presetId
        overlayManager.currentDimAlpha = dimAlpha

        val backSent = globalActionGate.dispatch(AccessibilityService.GLOBAL_ACTION_BACK) {
            service.performGlobalAction(it)
        }
        if (!backSent) {
            Log.w(TAG, "Launcher BACK was refused; continuing with the FocusGuard protection overlay")
        }
        DebugTraceLog.d("Launcher.handle gen=$generation backSent=$backSent reason=$reason")

        val homeSent = AtomicBoolean(false)
        val postedElapsed = android.os.SystemClock.elapsedRealtime()
        val postedUptime = android.os.SystemClock.uptimeMillis()
        val watchdogSettled = DebugTraceLog.armWatchdog("launcher:$generation")

        val showRunnable = Runnable {
            watchdogSettled.set(true)
            val lagElapsed = android.os.SystemClock.elapsedRealtime() - postedElapsed
            val lagUptime = android.os.SystemClock.uptimeMillis() - postedUptime
            val retryOk = attemptPolicy.shouldRetry(overlayManager.isOverlayShowing, generation)
            DebugTraceLog.d("Launcher.showRunnable gen=$generation elapsed=${lagElapsed}ms uptime=${lagUptime}ms retryOk=$retryOk showing=${overlayManager.isOverlayShowing}")
            if (lagElapsed > 250L) {
                Log.w(TAG, "MAIN_LOOPER_LAG launcher show delayed: elapsed=${lagElapsed}ms uptime=${lagUptime}ms (expected=${POPUP_DISMISS_SETTLE_DELAY_MS}ms)")
            }
            if (retryOk) {
                showLauncherOverlay(service, pkg, duration, customMessage, homeSent, generation)
            }
        }
        pendingShowRunnable = showRunnable
        mainHandler.postDelayed(showRunnable, POPUP_DISMISS_SETTLE_DELAY_MS)

        val retryRunnable = Runnable {
            val retryOk = attemptPolicy.shouldRetry(overlayManager.isOverlayShowing, generation)
            DebugTraceLog.d("Launcher.retryRunnable gen=$generation retryOk=$retryOk showing=${overlayManager.isOverlayShowing}")
            if (retryOk) {
                Log.w(TAG, "Launcher overlay was not attached; retrying once")
                showLauncherOverlay(service, pkg, duration, customMessage, homeSent, generation)
                val failRunnable = Runnable {
                    if (attemptPolicy.shouldRetry(overlayManager.isOverlayShowing, generation)) {
                        attemptPolicy.onAttachFailed(generation)
                        DebugTraceLog.d("Launcher.failRunnable gen=$generation marked failed")
                        Log.e(TAG, "Launcher overlay retry failed; allowing a later attempt")
                    }
                }
                pendingFailRunnable = failRunnable
                mainHandler.postDelayed(failRunnable, OVERLAY_RETRY_DELAY_MS)
            }
        }
        pendingRetryRunnable = retryRunnable
        mainHandler.postDelayed(retryRunnable, POPUP_DISMISS_SETTLE_DELAY_MS + OVERLAY_RETRY_DELAY_MS)

        scope.launch {
            repository.logEvent(
                EventType.UNINSTALL_ATTEMPT,
                "Target=FocusGuard Launcher | Pkg=$pkg | $reason"
            )
        }
    }

    private fun showLauncherOverlay(
        service: AccessibilityService,
        pkg: String,
        duration: Int,
        customMessage: String?,
        homeSent: AtomicBoolean,
        generation: Long
    ) {
        overlayManager.showOverlay(
            durationSeconds = duration,
            blockType = OverlayBlockType.UNINSTALL_ATTEMPT,
            targetName = service.getString(R.string.uninstall_protection_overlay_target),
            sourcePackage = pkg,
            description = service.getString(R.string.uninstall_protection_overlay_description),
            customMessage = customMessage,
            sendHomeOnDismiss = false,
            onAttached = {
                if (overlayManager.isOverlayShowing) {
                    clearPendingRunnables()
                    attemptPolicy.onOverlayAttached(generation)
                    sendHomeAfterOverlayAttached(service, homeSent)
                }
            },
            onDismissed = {
                clearPendingRunnables()
                attemptPolicy.onOverlayDismissed()
            }
        )
    }

    private fun sendHomeAfterOverlayAttached(
        service: AccessibilityService,
        homeSent: AtomicBoolean
    ) {
        if (!homeSent.compareAndSet(false, true)) return

        val sent = globalActionGate.dispatch(AccessibilityService.GLOBAL_ACTION_HOME) {
            service.performGlobalAction(it)
        }
        if (sent) return

        try {
            service.startActivity(
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
            )
            Log.w(TAG, "Global HOME action was refused; launched the HOME intent after overlay attachment")
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, "No HOME activity was available after the launcher overlay attached", e)
        }
    }
}
