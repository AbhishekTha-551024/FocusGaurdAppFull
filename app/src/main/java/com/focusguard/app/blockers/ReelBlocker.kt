package com.focusguard.app.blockers

import android.content.res.Resources
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.core.model.BlockAction
import com.focusguard.app.core.model.ReelTargetRegistry
import com.focusguard.app.domain.model.ShortVideoSurface
import com.focusguard.app.utils.SafeNodeUtils
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ReelBlocker
 * ===========
 * Android Accessibility adapter delegating layered, version-tolerant short-form video
 * detection to pure [ReelScreenMatcher].
 */
@Singleton
class ReelBlocker @Inject constructor() {

    companion object {
        const val YOUTUBE_PACKAGE = ReelTargetRegistry.YOUTUBE_PACKAGE
        const val INSTAGRAM_PACKAGE = ReelTargetRegistry.INSTAGRAM_PACKAGE
        const val FACEBOOK_PACKAGE = ReelTargetRegistry.FACEBOOK_PACKAGE
        const val FACEBOOK_LITE_PACKAGE = ReelTargetRegistry.FACEBOOK_LITE_PACKAGE
        const val SNAPCHAT_PACKAGE = ReelTargetRegistry.SNAPCHAT_PACKAGE
        const val TIKTOK_PACKAGE = ReelTargetRegistry.TIKTOK_PACKAGE
        const val TIKTOK_LITE_PACKAGE = ReelTargetRegistry.TIKTOK_LITE_PACKAGE
        const val REDDIT_PACKAGE = ReelTargetRegistry.REDDIT_PACKAGE
        private const val MAX_SNAPSHOT_NODES = 240
    }

    fun isTargetPackage(packageName: String): Boolean =
        ReelTargetRegistry.targets.any { it.packageName.equals(packageName, ignoreCase = true) }

    fun detectShortVideoSurface(
        e: AccessibilityEvent?,
        rootNode: AccessibilityNodeInfo?,
        targetPackage: String? = null
    ): ShortVideoSurface? {
        val pkg = e?.packageName?.toString() ?: targetPackage ?: rootNode?.packageName?.toString() ?: ""
        if (!isTargetPackage(pkg)) return null

        val metrics = Resources.getSystem().displayMetrics
        val eventSignals = e?.let { buildEventSignals(it, pkg) }
        val rootSnapshot = rootNode?.let { toSnapshot(it) }
        return ReelScreenMatcher.detectSurface(
            event = eventSignals,
            root = rootSnapshot,
            targetPackage = pkg,
            screenWidth = metrics.widthPixels,
            screenHeight = metrics.heightPixels
        )
    }

    fun isReelsOrShortsDetected(
        e: AccessibilityEvent?,
        rootNode: AccessibilityNodeInfo?,
        targetPackage: String? = null
    ): Boolean = detectShortVideoSurface(e, rootNode, targetPackage) != null

    fun isShortsDetectedFast(e: AccessibilityEvent, rootNode: AccessibilityNodeInfo?): Boolean =
        isReelsOrShortsDetected(e, rootNode, YOUTUBE_PACKAGE)

    suspend fun inspectNodeTree(
        rootNode: AccessibilityNodeInfo,
        packageName: String,
        onBlockTriggered: (BlockAction) -> Unit
    ) {
        val config = ReelTargetRegistry.targets.firstOrNull { it.packageName.equals(packageName, ignoreCase = true) } ?: return
        if (isReelsOrShortsDetected(e = null, rootNode = rootNode, targetPackage = packageName)) {
            onBlockTriggered(config.blockAction)
        }
    }

    private fun buildEventSignals(e: AccessibilityEvent, pkg: String): ReelEventSignals {
        val src = try { e.source } catch (_: Exception) { null }
        val srcId: String
        val srcBounds: ReelBounds?
        if (src != null) {
            try {
                srcId = src.viewIdResourceName.orEmpty()
                val rect = Rect().also { src.getBoundsInScreen(it) }
                srcBounds = ReelBounds(rect.left, rect.top, rect.right, rect.bottom)
            } finally {
                SafeNodeUtils.safeRecycle(src)
            }
        } else {
            srcId = ""
            srcBounds = null
        }
        return ReelEventSignals(
            packageName = pkg,
            className = e.className?.toString().orEmpty(),
            contentDescription = e.contentDescription?.toString().orEmpty(),
            texts = e.text.map { it.toString() },
            sourceViewId = srcId,
            sourceBounds = srcBounds
        )
    }

    private fun toSnapshot(root: AccessibilityNodeInfo): ReelNodeSnapshot {
        val budget = intArrayOf(MAX_SNAPSHOT_NODES)
        return buildSnapshot(root, budget)
    }

    private fun buildSnapshot(node: AccessibilityNodeInfo, budget: IntArray): ReelNodeSnapshot {
        budget[0]--
        val rect = Rect()
        try {
            node.getBoundsInScreen(rect)
        } catch (_: Exception) {
            rect.setEmpty()
        }
        val children = if (budget[0] > 0) {
            val count = node.childCount.coerceAtMost(32)
            buildList(count) {
                for (i in 0 until count) {
                    if (budget[0] <= 0) break
                    val child = try { node.getChild(i) } catch (_: Exception) { null } ?: continue
                    add(buildSnapshot(child, budget))
                    SafeNodeUtils.safeRecycle(child)
                }
            }
        } else {
            emptyList()
        }
        return ReelNodeSnapshot(
            className = try { node.className?.toString() } catch (_: Exception) { null },
            viewId = try { node.viewIdResourceName } catch (_: Exception) { null },
            text = try { node.text?.toString() } catch (_: Exception) { null },
            contentDescription = try { node.contentDescription?.toString() } catch (_: Exception) { null },
            isSelected = try { node.isSelected } catch (_: Exception) { false },
            isScrollable = try { node.isScrollable } catch (_: Exception) { false },
            bounds = ReelBounds(rect.left, rect.top, rect.right, rect.bottom),
            children = children
        )
    }
}
