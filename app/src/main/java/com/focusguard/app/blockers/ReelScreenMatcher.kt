package com.focusguard.app.blockers

import com.focusguard.app.core.model.ReelTargetRegistry
import com.focusguard.app.domain.model.ShortVideoSurface

/**
 * Pure Kotlin, version-tolerant short-form video detector.
 * Evaluates view-IDs, multi-locale selected tabs, event properties, and on-screen
 * structural video-pager + reel-cluster signals without any android.* dependencies.
 */
internal object ReelScreenMatcher {

    fun detectSurface(
        event: ReelEventSignals?,
        root: ReelNodeSnapshot?,
        targetPackage: String?,
        screenWidth: Int,
        screenHeight: Int
    ): ShortVideoSurface? {
        val pkg = (event?.packageName?.takeIf { it.isNotBlank() } ?: targetPackage.orEmpty()).lowercase()
        if (pkg.isBlank() || ReelTargetRegistry.targets.none { it.packageName.equals(pkg, ignoreCase = true) }) {
            return null
        }

        if (root != null && matchesVersionedViewIds(root, pkg, screenWidth, screenHeight)) {
            return ShortVideoSurface.PLAYER_FEED
        }
        if (root != null && isReelsTabSelected(root, pkg, screenWidth, screenHeight)) {
            return if (pkg == ReelTargetRegistry.YOUTUBE_PACKAGE) ShortVideoSurface.SHORTS_TAB
            else ShortVideoSurface.REELS_TAB
        }
        if (pkg == ReelTargetRegistry.FACEBOOK_PACKAGE || pkg == ReelTargetRegistry.FACEBOOK_LITE_PACKAGE) {
            if (event != null && matchesFacebookClassOrViewId(event, screenWidth, screenHeight)) {
                return ShortVideoSurface.SHARED_LINK_OR_PLAYER
            }
            if (root != null && isNonReelsFacebookTabSelected(root, screenWidth, screenHeight)) return null
        }
        if (event != null && matchesEventSignals(event, pkg, screenWidth, screenHeight)) {
            return ShortVideoSurface.SHARED_LINK_OR_PLAYER
        }
        if (root != null && matchesStructuralOrFullScreenHeuristic(root, pkg, screenWidth, screenHeight)) {
            return ShortVideoSurface.PLAYER_FEED
        }
        return null
    }

    fun isDetected(
        event: ReelEventSignals?,
        root: ReelNodeSnapshot?,
        targetPackage: String?,
        screenWidth: Int,
        screenHeight: Int
    ): Boolean = detectSurface(event, root, targetPackage, screenWidth, screenHeight) != null

    private fun isNonReelsFacebookTabSelected(root: ReelNodeSnapshot, screenW: Int, screenH: Int): Boolean {
        var foundOtherSelected = false
        visit(root, limit = 80) { node ->
            if (foundOtherSelected) return@visit
            if (!node.isSelected || !node.bounds.isVisibleOnScreen(screenW, screenH)) return@visit
            val cls = node.className.orEmpty()
            val label = node.contentDescription?.trim()?.lowercase().orEmpty().ifBlank { node.text?.trim()?.lowercase().orEmpty() }
            if ((cls.contains("Tab", ignoreCase = true) || label.contains(", tab ")) &&
                label.isNotBlank() &&
                ReelDetectionProfiles.FACEBOOK_REELS_TAB_PREFIXES.none { label == it || label.startsWith("$it,") || label.startsWith("$it ") }
            ) {
                foundOtherSelected = true
            }
        }
        return foundOtherSelected
    }

    private fun matchesFacebookClassOrViewId(event: ReelEventSignals, screenW: Int, screenH: Int): Boolean {
        if (event.className.isNotBlank() &&
            ReelDetectionProfiles.FACEBOOK_REELS_CLASS_NAMES.any { event.className.contains(it, ignoreCase = true) }
        ) return true
        val srcRes = event.sourceViewId.lowercase()
        return srcRes.isNotBlank() &&
            event.sourceBounds?.isOnScreenFullScreen(screenW, screenH) == true &&
            (srcRes.contains("reel") || srcRes.contains("fb_shorts"))
    }

    private fun matchesVersionedViewIds(
        root: ReelNodeSnapshot,
        pkg: String,
        screenW: Int,
        screenH: Int
    ): Boolean {
        val config = ReelTargetRegistry.targets.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) } ?: return false
        val candidateIds = (listOf(config.targetViewId) + config.alternateViewIds).map { it.lowercase() }.toSet()
        var matched = false
        visit(root) { node ->
            if (!matched) {
                val vid = node.viewId?.lowercase()
                if (vid != null && vid in candidateIds && node.bounds.isOnScreenFullScreen(screenW, screenH)) {
                    matched = true
                }
            }
        }
        return matched
    }

    private fun isReelsTabSelected(
        root: ReelNodeSnapshot,
        pkg: String,
        screenW: Int,
        screenH: Int
    ): Boolean {
        var matched = false
        visit(root) { node ->
            if (matched) return@visit
            val vid = node.viewId?.lowercase().orEmpty()
            val cls = node.className.orEmpty()
            val desc = node.contentDescription?.trim()?.lowercase().orEmpty()
            val txt = node.text?.trim()?.lowercase().orEmpty()
            val label = desc.ifBlank { txt }
            val visible = node.bounds.isVisibleOnScreen(screenW, screenH)

            when (pkg) {
                ReelTargetRegistry.FACEBOOK_PACKAGE, ReelTargetRegistry.FACEBOOK_LITE_PACKAGE -> {
                    if (vid == "com.facebook.katana:id/reels_tab" && node.isSelected) {
                        matched = true
                    } else if (visible && node.isSelected &&
                        (cls.contains("Tab", ignoreCase = true) || label.contains(", tab ")) &&
                        ReelDetectionProfiles.FACEBOOK_REELS_TAB_PREFIXES.any { prefix ->
                            label == prefix || label.startsWith("$prefix,") || label.startsWith("$prefix ")
                        }
                    ) {
                        matched = true
                    }
                }
                ReelTargetRegistry.INSTAGRAM_PACKAGE -> {
                    if (visible && node.isSelected &&
                        (cls.contains("Tab", ignoreCase = true) || vid.contains("tab")) &&
                        ReelDetectionProfiles.INSTAGRAM_REELS_TAB_KEYWORDS.any { label.contains(it) }
                    ) {
                        matched = true
                    }
                }
                ReelTargetRegistry.YOUTUBE_PACKAGE -> {
                    if (visible && node.isSelected &&
                        ReelDetectionProfiles.YOUTUBE_SHORTS_TAB_KEYWORDS.any { label.contains(it) }
                    ) {
                        matched = true
                    }
                }
            }
        }
        return matched
    }

    private fun matchesEventSignals(
        event: ReelEventSignals,
        pkg: String,
        screenW: Int,
        screenH: Int
    ): Boolean {
        if (event.className.isNotBlank()) {
            val matchedClass = when (pkg) {
                ReelTargetRegistry.YOUTUBE_PACKAGE ->
                    ReelDetectionProfiles.SHORTS_CLASS_NAMES.any { event.className.contains(it, ignoreCase = true) }
                ReelTargetRegistry.INSTAGRAM_PACKAGE ->
                    ReelDetectionProfiles.INSTAGRAM_REELS_CLASS_NAMES.any { event.className.contains(it, ignoreCase = true) }
                ReelTargetRegistry.FACEBOOK_PACKAGE, ReelTargetRegistry.FACEBOOK_LITE_PACKAGE ->
                    ReelDetectionProfiles.FACEBOOK_REELS_CLASS_NAMES.any { event.className.contains(it, ignoreCase = true) }
                ReelTargetRegistry.SNAPCHAT_PACKAGE ->
                    ReelDetectionProfiles.SNAPCHAT_SPOTLIGHT_CLASS_NAMES.any { event.className.contains(it, ignoreCase = true) }
                ReelTargetRegistry.TIKTOK_PACKAGE, ReelTargetRegistry.TIKTOK_LITE_PACKAGE ->
                    ReelDetectionProfiles.TIKTOK_CLASS_NAMES.any { event.className.contains(it, ignoreCase = true) }
                else -> false
            }
            if (matchedClass) return true
        }

        val descs = when (pkg) {
            ReelTargetRegistry.YOUTUBE_PACKAGE -> ReelDetectionProfiles.YOUTUBE_SHORTS_DESCS
            ReelTargetRegistry.INSTAGRAM_PACKAGE -> ReelDetectionProfiles.INSTAGRAM_REELS_DESCS
            ReelTargetRegistry.FACEBOOK_PACKAGE, ReelTargetRegistry.FACEBOOK_LITE_PACKAGE -> ReelDetectionProfiles.FACEBOOK_REELS_DESCS
            ReelTargetRegistry.SNAPCHAT_PACKAGE -> ReelDetectionProfiles.SNAPCHAT_SPOTLIGHT_DESCS
            ReelTargetRegistry.TIKTOK_PACKAGE, ReelTargetRegistry.TIKTOK_LITE_PACKAGE -> ReelDetectionProfiles.TIKTOK_DESCS
            else -> emptySet()
        }
        val requiresFullScreen = pkg != ReelTargetRegistry.YOUTUBE_PACKAGE
        val strictDescs = if (pkg == ReelTargetRegistry.FACEBOOK_PACKAGE || pkg == ReelTargetRegistry.FACEBOOK_LITE_PACKAGE) {
            ReelDetectionProfiles.FACEBOOK_EXACT_FULLSCREEN_DESCS
        } else descs
        val descMatch = strictDescs.any { event.contentDescription.trim().equals(it, ignoreCase = true) } ||
            (pkg != ReelTargetRegistry.FACEBOOK_PACKAGE && pkg != ReelTargetRegistry.FACEBOOK_LITE_PACKAGE &&
                (descs.any { event.contentDescription.contains(it, ignoreCase = true) } ||
                    event.texts.any { t -> descs.any { t.contains(it, ignoreCase = true) } }))
        if (descMatch && (!requiresFullScreen || event.sourceBounds?.isOnScreenFullScreen(screenW, screenH) == true)) return true

        val srcRes = event.sourceViewId.lowercase()
        if (srcRes.isNotBlank() && event.sourceBounds?.isOnScreenFullScreen(screenW, screenH) == true) {
            return when (pkg) {
                ReelTargetRegistry.INSTAGRAM_PACKAGE ->
                    srcRes.contains("clips_viewer") || srcRes.contains("reels_viewer_view_pager")
                ReelTargetRegistry.YOUTUBE_PACKAGE ->
                    srcRes.contains("reel_watch_fragment") || srcRes.contains("shorts_player_view")
                else ->
                    srcRes.contains("reel") || srcRes.contains("shorts") || srcRes.contains("clips_viewer")
            }
        }
        return false
    }

    private fun matchesStructuralOrFullScreenHeuristic(
        root: ReelNodeSnapshot,
        pkg: String,
        screenW: Int,
        screenH: Int
    ): Boolean {
        if (pkg == ReelTargetRegistry.FACEBOOK_PACKAGE || pkg == ReelTargetRegistry.FACEBOOK_LITE_PACKAGE) {
            return matchesFacebookReelsStructure(root, screenW, screenH)
        }
        val heuristicDescs = when (pkg) {
            ReelTargetRegistry.YOUTUBE_PACKAGE -> ReelDetectionProfiles.YOUTUBE_SHORTS_DESCS
            ReelTargetRegistry.INSTAGRAM_PACKAGE -> ReelDetectionProfiles.INSTAGRAM_REELS_DESCS
            else -> emptySet()
        }
        if (heuristicDescs.isEmpty()) return false
        var matched = false
        visit(root) { node ->
            if (!matched && node.bounds.isOnScreenFullScreen(screenW, screenH)) {
                val combined = "${node.text.orEmpty()} ${node.contentDescription.orEmpty()}"
                if (heuristicDescs.any { combined.contains(it, ignoreCase = true) }) {
                    matched = true
                }
            }
        }
        return matched
    }

    /**
     * Version-tolerant Facebook Reels detection:
     * Requires on-screen full-screen bounds (eliminating offscreen ViewPager pages and small Feed cards)
     * plus either exact full-screen Reel semantics or a full-screen vertical video pager with Reels controls.
     */
    private fun matchesFacebookReelsStructure(
        root: ReelNodeSnapshot,
        screenW: Int,
        screenH: Int
    ): Boolean {
        var hasFullScreenVerticalPager = false
        var hasFullScreenReelSemantics = false
        var hasOnScreenVideoControls = false
        var hasOnScreenPlaybackSeek = false
        var hasOnScreenReelsCreatorOrAudio = false
        var hasRightEdgeLike = false
        var hasRightEdgeComment = false
        var hasRightEdgeShare = false

        visit(root) { node ->
            val desc = node.contentDescription?.trim().orEmpty()
            val lowerDesc = desc.lowercase()
            val lowerTxt = node.text?.trim()?.lowercase().orEmpty()
            val cls = node.className.orEmpty()
            val onScreen = node.bounds.isVisibleOnScreen(screenW, screenH)

            if (node.bounds.isOnScreenFullScreen(screenW, screenH)) {
                if (node.isScrollable && (cls.contains("RecyclerView") || cls.contains("ViewPager"))) {
                    hasFullScreenVerticalPager = true
                }
                if (lowerDesc in ReelDetectionProfiles.FACEBOOK_EXACT_FULLSCREEN_DESCS ||
                    lowerDesc.contains("reels viewer") ||
                    lowerDesc.contains("short video player")
                ) {
                    hasFullScreenReelSemantics = true
                }
                if (lowerDesc.contains("tap to show video controls")) hasOnScreenVideoControls = true
            }

            if (onScreen) {
                if (lowerDesc.contains("playback position") && cls.contains("SeekBar")) {
                    hasOnScreenPlaybackSeek = true
                }
                if (lowerDesc.endsWith("'s reels") ||
                    lowerDesc.contains("use this audio") ||
                    lowerDesc.contains("remix with this reel")
                ) {
                    hasOnScreenReelsCreatorOrAudio = true
                }
                val nearRightEdge = node.bounds.left >= (screenW * 0.78f)
                if (nearRightEdge) {
                    if (lowerDesc.contains("like button") || lowerDesc.contains("reactions")) hasRightEdgeLike = true
                    if (lowerDesc.contains("comment")) hasRightEdgeComment = true
                    if (lowerDesc.contains("share")) hasRightEdgeShare = true
                }
            }
        }

        if (hasFullScreenReelSemantics) return true
        if (hasFullScreenVerticalPager && (hasOnScreenVideoControls || hasOnScreenPlaybackSeek)) {
            if (hasOnScreenReelsCreatorOrAudio) return true
            if (hasRightEdgeLike && hasRightEdgeComment && hasRightEdgeShare) return true
        }
        return false
    }

    private fun visit(node: ReelNodeSnapshot, limit: Int = 240, visitor: (ReelNodeSnapshot) -> Unit) {
        val queue = ArrayDeque<ReelNodeSnapshot>()
        queue.addLast(node)
        var visited = 0
        while (queue.isNotEmpty() && visited < limit) {
            val curr = queue.removeFirst()
            visited++
            visitor(curr)
            for (child in curr.children) {
                queue.addLast(child)
            }
        }
    }
}
