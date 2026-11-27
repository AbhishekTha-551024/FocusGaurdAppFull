package com.focusguard.app.overlay.manager

import android.view.View
import androidx.compose.ui.platform.ComposeView
import com.focusguard.app.utils.ServiceLifecycleOwner
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class OverlayBlockType {
    UNINSTALL_ATTEMPT,
    DEVICE_ADMIN_PROTECTION,
    ACCESSIBILITY_PROTECTION,
    SETTINGS_TAMPER,
    APP_BLOCK,
    KEYWORD_BLOCK,
    SCHEDULE_BLOCK,
    TIME_LIMIT_BLOCK,
    SHORT_OR_REEL_BLOCK,
    INCOGNITO_BLOCK,
    CLONER_BLOCK,
    SESSION_LOCK_BLOCK
}

/**
 * Deterministic owner for a single mounted overlay window.
 *
 * Every async callback (`view.post { onAttached() }`, Compose countdown/button `onDismiss`,
 * and the fallback `safetyTimeout`) closes over an instance of [OverlayMountSession] and checks
 * [isCurrent] before mutating window state or firing user callbacks. This guarantees that a slow
 * `onAttached()` or superseded timeout from an older overlay can never dismiss or hijack a newer
 * overlay mount, and guarantees `STARTED -> RESUMED -> DESTROYED` transitions run deterministically.
 */
internal class OverlayMountSession(
    val id: Long,
    val holdPackage: String?,
    val sendHomeOnDismiss: Boolean,
    val lifecycleOwner: ServiceLifecycleOwner
) {
    @Volatile
    var view: View? = null

    @Volatile
    var safetyTimeoutRunnable: Runnable? = null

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
            } catch (_: Exception) {
            }
            removeFromWindow(attachedView)
        }
        if (lifecycleStopped.compareAndSet(false, true)) {
            try {
                lifecycleOwner.stop()
            } catch (_: Exception) {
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
