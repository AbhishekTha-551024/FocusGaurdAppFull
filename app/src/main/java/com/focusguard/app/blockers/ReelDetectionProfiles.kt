package com.focusguard.app.blockers

import com.focusguard.app.core.model.ReelTargetRegistry
import kotlin.math.max
import kotlin.math.min

internal data class ReelBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    fun isOnScreenFullScreen(screenWidth: Int, screenHeight: Int): Boolean =
        isOnScreenInViewport(ReelBounds(0, 0, screenWidth, screenHeight))

    fun isVisibleOnScreen(screenWidth: Int, screenHeight: Int): Boolean =
        isVisibleInViewport(ReelBounds(0, 0, screenWidth, screenHeight))

    /**
     * Checks whether this node occupies full-screen / full-pane dimensions relative to
     * [viewport] (physical display in fullscreen, or window bounds in split-screen/floating).
     */
    fun isOnScreenInViewport(viewport: ReelBounds): Boolean {
        if (viewport.width < 200 || viewport.height < 250 || width <= 0 || height <= 0) return false
        val visibleW = min(right, viewport.right) - max(left, viewport.left)
        val visibleH = min(bottom, viewport.bottom) - max(top, viewport.top)
        return visibleW >= (viewport.width * 0.78f) && visibleH >= (viewport.height * 0.72f)
    }

    fun isVisibleInViewport(viewport: ReelBounds): Boolean {
        if (viewport.width <= 0 || viewport.height <= 0 || width <= 0 || height <= 0) return false
        val visibleW = min(right, viewport.right) - max(left, viewport.left)
        val visibleH = min(bottom, viewport.bottom) - max(top, viewport.top)
        return visibleW > 0 && visibleH > 0
    }
}

internal data class ReelNodeSnapshot(
    val className: String? = null,
    val viewId: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val isSelected: Boolean = false,
    val isScrollable: Boolean = false,
    val bounds: ReelBounds = ReelBounds(0, 0, 0, 0),
    val children: List<ReelNodeSnapshot> = emptyList()
)

internal data class ReelEventSignals(
    val packageName: String,
    val className: String = "",
    val contentDescription: String = "",
    val texts: List<String> = emptyList(),
    val sourceViewId: String = "",
    val sourceBounds: ReelBounds? = null
)

/**
 * Pure Kotlin version-tolerant profiles for short-form video surfaces (Reels / Shorts / Spotlight).
 * View IDs live in [ReelTargetRegistry]; this object supplies structural, class-name,
 * and multi-locale accessibility description profiles.
 */
internal object ReelDetectionProfiles {

    val SHORTS_CLASS_NAMES = setOf(
        "ReelWatchFragment",
        "ShortsPlayer",
        "ReelPlayerView",
        "ShortsFragment",
        "ShortsActivity",
        "ReelPlayerFragment"
    )

    val INSTAGRAM_REELS_CLASS_NAMES = setOf(
        "ClipsViewerActivity",
        "ClipsViewerFragment",
        "ReelsViewerFragment",
        "ClipsViewActivity",
        "ClipsViewerLauncher"
    )

    val FACEBOOK_REELS_CLASS_NAMES = setOf(
        "FbShortsViewerActivity",
        "ReelsViewerActivity",
        "ShortsViewerActivity",
        "FbReelsViewerFragment",
        "FbShortsViewerFragment",
        "ReelsMediaActivity"
    )

    val SNAPCHAT_SPOTLIGHT_CLASS_NAMES = setOf(
        "SpotlightFragment",
        "SpotlightPlayer",
        "SpotlightActivity"
    )

    val TIKTOK_CLASS_NAMES = setOf(
        "DetailActivity",
        "LiveRoomActivity"
    )

    val YOUTUBE_SHORTS_DESCS = setOf(
        "Shorts",
        "Remix this video",
        "Sound used in this video",
        "Dislike this video"
    )

    val INSTAGRAM_REELS_DESCS = setOf(
        "reels viewer",
        "reel video",
        "Use audio",
        "Audio used in this Reel",
        "Remix this reel",
        "Original audio",
        "Watch more Reels",
        "scroll up for next video"
    )

    val FACEBOOK_REELS_DESCS = setOf(
        "Facebook Reels",
        "reels viewer",
        "short video player",
        "Original audio",
        "Remix with this reel",
        "Use this audio"
    )

    /** Exact full-screen node labels/descriptions seen on Litho-based Facebook Reels (v588+). */
    val FACEBOOK_EXACT_FULLSCREEN_DESCS = setOf(
        "reel",
        "reels"
    )

    /** Multi-locale selected tab labels for Reels / Shorts navigation tabs. */
    val FACEBOOK_REELS_TAB_PREFIXES = listOf(
        "reels",
        "reel",
        "रील्स",
        "रिल्स",
        "vídeos cortos",
        "videos cortos",
        "vídeos curtos",
        "vidéos courtes",
        "kurzvideos"
    )

    val INSTAGRAM_REELS_TAB_KEYWORDS = listOf("reels", "रील्स")
    val YOUTUBE_SHORTS_TAB_KEYWORDS = listOf("shorts", "शॉर्ट्स")

    val SNAPCHAT_SPOTLIGHT_DESCS = setOf(
        "Spotlight",
        "Spotlight page",
        "Remix with Snap"
    )

    val TIKTOK_DESCS = setOf(
        "TikTok video",
        "TikTok LIVE",
        "original sound",
        "Duet with",
        "Stitch with",
        "View in TikTok"
    )
}
