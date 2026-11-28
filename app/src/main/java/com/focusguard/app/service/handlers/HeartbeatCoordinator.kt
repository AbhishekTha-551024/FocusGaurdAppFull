package com.focusguard.app.service.handlers

import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.blockers.ReelBlocker
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.data.repository.isShortFormContentBlocked
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.tracker.BrowserHeartbeatTracker
import com.focusguard.app.tracker.BrowserUrlTracker
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates browser URL, YouTube, Reels, and keyword background heartbeat sweeps
 * when foreground package transitions occur.
 */
@Singleton
class HeartbeatCoordinator @Inject constructor(
    private val browserUrlTracker: BrowserUrlTracker,
    private val reelBlocker: ReelBlocker,
    private val repository: FocusGuardRepository,
    private val browserHeartbeatTracker: BrowserHeartbeatTracker
) {
    fun updateHeartbeat(
        pkg: String,
        scope: CoroutineScope,
        isOverlayShowing: () -> Boolean,
        rootProvider: () -> AccessibilityNodeInfo?,
        getCachedAppLabel: (String) -> String,
        onTriggerBlock: (BlockReason) -> Unit
    ) {
        val isBrowser = browserUrlTracker.isSupportedBrowser(pkg)
        val isYt = browserUrlTracker.isYouTubePackage(pkg)
        val isReelTarget = reelBlocker.isTargetPackage(pkg)
        val isReelBlockedForPkg = repository.isShortFormContentBlocked(pkg)
        val hasKeywords = repository.getFastBlockedKeywords().isNotEmpty()
        val isAdultShieldEnabled = repository.isFastAdultContentBlockEnabled()
        val shouldStartHeartbeat = (isBrowser || isYt || (isReelTarget && isReelBlockedForPkg) || hasKeywords || isAdultShieldEnabled) &&
                !browserUrlTracker.isMessagingOrChatPackage(pkg)

        if (shouldStartHeartbeat) {
            browserHeartbeatTracker.startHeartbeat(
                scope = scope,
                packageName = pkg,
                appLabelProvider = getCachedAppLabel,
                isOverlayShowing = isOverlayShowing,
                rootProvider = rootProvider,
                onViolation = onTriggerBlock
            )
        } else {
            browserHeartbeatTracker.stopHeartbeat()
        }
    }
}
