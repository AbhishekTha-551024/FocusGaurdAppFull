package com.focusguard.app.overlay.manager

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.SystemClock
import android.util.Log
import java.lang.ref.WeakReference

private const val HOLD_WATCH_INTERVAL_MS = 500L
private const val HOLD_RELEASE_MISSES = 2
private const val HOLD_MOUNT_GRACE_MS = 1500L

/**
 * Polls active accessibility windows to release a held shield once its blocked package genuinely
 * leaves the foreground, using a mount grace window and consecutive-miss debounce so transient
 * window recreation does not drop the shield prematurely.
 */
internal class OverlayHoldWatcher(
    private val mainHandler: Handler,
    private val serviceProvider: () -> WeakReference<AccessibilityService>?,
    private val isOverlayShowingProvider: () -> Boolean,
    private val holdPackageProvider: () -> String?,
    private val onReleaseHeldShield: () -> Unit
) {
    private var holdWatchRunnable: Runnable? = null
    private var holdMissCount = 0
    private var holdMountedAtElapsed = 0L
    private var lastHoldCheckAtElapsed = 0L

    fun start() {
        stop()
        holdMissCount = 0
        holdMountedAtElapsed = SystemClock.elapsedRealtime()
        val watcher = object : Runnable {
            override fun run() {
                if (!isOverlayShowingProvider() || holdPackageProvider().isNullOrBlank()) return
                if (releaseHeldShieldIfForegroundLeft()) return
                mainHandler.postDelayed(this, HOLD_WATCH_INTERVAL_MS)
            }
        }
        holdWatchRunnable = watcher
        mainHandler.postDelayed(watcher, HOLD_WATCH_INTERVAL_MS)
    }

    fun stop() {
        holdWatchRunnable?.let { mainHandler.removeCallbacks(it) }
        holdWatchRunnable = null
        holdMissCount = 0
    }

    fun releaseHeldShieldIfForegroundLeft(): Boolean {
        val heldPackage = holdPackageProvider() ?: return false
        val service = serviceProvider()?.get() ?: return false
        val now = SystemClock.elapsedRealtime()
        if (now - holdMountedAtElapsed < HOLD_MOUNT_GRACE_MS) return false
        if (now - lastHoldCheckAtElapsed < HOLD_WATCH_INTERVAL_MS) return false
        lastHoldCheckAtElapsed = now
        if (ActiveWindowProbe.isPackageInForeground(service, heldPackage)) {
            holdMissCount = 0
            return false
        }
        holdMissCount++
        if (holdMissCount < HOLD_RELEASE_MISSES) return false
        Log.i("FGBlockOverlay", "Held shield: $heldPackage left the foreground -> releasing")
        onReleaseHeldShield()
        return true
    }
}
