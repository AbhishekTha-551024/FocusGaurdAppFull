package com.focusguard.app.service.handlers

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.blockers.ReelBlocker
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.data.repository.isShortFormContentBlocked
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.ShortVideoPlatform
import com.focusguard.app.domain.model.ShortVideoSurface
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.service.utils.DebugTraceLog
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReelDetectionHandler @Inject constructor(
    private val reelBlocker: ReelBlocker,
    private val repository: FocusGuardRepository
) {
    fun isTargetPackage(pkg: String): Boolean = reelBlocker.isTargetPackage(pkg)

    fun isReelBlockedForPkg(pkg: String): Boolean = repository.isShortFormContentBlocked(pkg)

    fun detectReelOrShort(
        e: AccessibilityEvent?,
        rootNode: AccessibilityNodeInfo?,
        pkg: String,
        appLabel: String,
        isDebounceElapsed: Boolean,
        isOverlayShowing: Boolean
    ): BlockReason.ReelsOrShortsBlocked? {
        if (!reelBlocker.isTargetPackage(pkg)) return null
        if (!isReelBlockedForPkg(pkg)) return null

        val surface = reelBlocker.detectShortVideoSurface(e, rootNode, pkg) ?: return null
        if (!isOverlayShowing && isDebounceElapsed) {
            if (BuildConfig.DEBUG) DebugTraceLog.d("Reel.blocked pkg=$pkg surface=$surface")
            return BlockReason.ReelsOrShortsBlocked(
                sourceApp = TriggerAppInfo(pkg, appLabel),
                platform = platformForPackage(pkg),
                surface = surface
            )
        }
        return null
    }

    companion object {
        fun platformForPackage(pkg: String): ShortVideoPlatform = when (pkg.lowercase()) {
            ReelBlocker.INSTAGRAM_PACKAGE -> ShortVideoPlatform.INSTAGRAM_REELS
            ReelBlocker.FACEBOOK_PACKAGE, ReelBlocker.FACEBOOK_LITE_PACKAGE -> ShortVideoPlatform.FACEBOOK_REELS
            ReelBlocker.SNAPCHAT_PACKAGE -> ShortVideoPlatform.SNAPCHAT_SPOTLIGHT
            ReelBlocker.TIKTOK_PACKAGE, ReelBlocker.TIKTOK_LITE_PACKAGE -> ShortVideoPlatform.TIKTOK
            ReelBlocker.REDDIT_PACKAGE -> ShortVideoPlatform.REDDIT_SHORT_VIDEO
            else -> ShortVideoPlatform.YOUTUBE_SHORTS
        }
    }
}
