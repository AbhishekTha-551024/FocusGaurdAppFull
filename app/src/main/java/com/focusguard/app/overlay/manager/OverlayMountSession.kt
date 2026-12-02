package com.focusguard.app.overlay.manager

import android.util.Log
import android.view.View
import androidx.compose.ui.platform.ComposeView
import com.focusguard.app.utils.ServiceLifecycleOwner
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Deterministic owner for a single mounted overlay window.
 *
 * Every async callback (`view.post { onAttached() }`, Compose countdown/button `onDismiss`,
 * and the fallback `safetyTimeout`) closes over an instance of [OverlayMountSession] and checks
 * [OverlaySessionTracker.isCurrent] before mutating window state or firing user callbacks.
 * When a different [BlockReason] updates the overlay in place, [holdPackage],
 * [sendHomeOnDismiss], and [onDismissedCallback] update cleanly on this session without
 * tearing down the WindowManager view.
 */
internal class OverlayMountSession(
    val id: Long,
    @Volatile var holdPackage: String?,
    @Volatile var sendHomeOnDismiss: Boolean,
    val lifecycleOwner: ServiceLifecycleOwner,
    @Volatile var onDismissedCallback: () -> Unit = {}
) {
    @Volatile
    var view: View? = null

    @Volatile
    var safetyTimeoutRunnable: Runnable? = null

    @Volatile var onMindfulExit: (() -> Unit)? = null

    private val attachedFired = AtomicBoolean(false)
    private val dismissedFired = AtomicBoolean(false)
    private val lifecycleStopped = AtomicBoolean(false)

    fun startLifecycle() {
        lifecycleOwner.start()
    }

    fun tryMarkAttached(): Boolean = attachedFired.compareAndSet(false, true)

    fun tryMarkDismissed(): Boolean = dismissedFired.compareAndSet(false, true)

    fun disposeViewAndStopLifecycle(removeFromWindow: (View) -> Unit) {
        view?.let { attachedView ->
            view = null
            try {
                (attachedView as? ComposeView)?.disposeComposition()
            } catch (error: Exception) {
                Log.w("FGBlockOverlay", "Composition disposal failed: ${error.javaClass.simpleName}")
            }
            removeFromWindow(attachedView)
        }
        if (lifecycleStopped.compareAndSet(false, true)) {
            try {
                lifecycleOwner.stop()
            } catch (error: Exception) {
                Log.w("FGBlockOverlay", "Overlay lifecycle stop failed: ${error.javaClass.simpleName}")
            }
        }
    }
}

/**
 * Pure monotonic session tracker separating token allocation and active-session ownership from
 * Android [android.view.WindowManager] calls so stale callback suppression is unit-testable.
 */
internal class OverlaySessionTracker {
    private val nextId = AtomicLong(1L)

    @Volatile
    var activeSessionId: Long = 0L
        private set

    fun beginSession(): Long {
        val id = nextId.getAndIncrement()
        activeSessionId = id
        return id
    }

    fun isCurrent(sessionId: Long): Boolean = sessionId != 0L && activeSessionId == sessionId

    fun endSession(sessionId: Long): Boolean {
        if (activeSessionId != sessionId) return false
        activeSessionId = 0L
        return true
    }

    fun clearAll() {
        activeSessionId = 0L
    }
}
