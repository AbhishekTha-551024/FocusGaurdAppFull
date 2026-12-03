package com.focusguard.app.service.handlers

import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.service.utils.DebugTraceLog
import com.focusguard.app.utils.SafeNodeUtils
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:Launcher"
private const val SLOT_SCAN_NODE_LIMIT = 400
private const val ICON_CACHE_TTL_MS = 10_000L

enum class LauncherTarget {
    FOCUSGUARD,
    OTHER,
    UNKNOWN
}

/**
 * Classifies launcher interaction targets strictly as FOCUSGUARD, OTHER, or UNKNOWN and
 * caches the desktop FocusGuard icon slot without letting mid-animation frames overwrite it.
 */
@Singleton
class LauncherTargetResolver @Inject constructor() {

    var lastFocusGuardIconBounds: Rect? = null
        private set
    var lastFocusGuardIconTimestamp: Long = 0L
        private set
    private var lastFocusGuardPageIndicator: String? = null
    private var missingFocusGuardSince: Long = 0L

    fun clearCachedBounds(reason: String = "cleared") {
        if (lastFocusGuardIconBounds != null && BuildConfig.DEBUG) {
            DebugTraceLog.d("Launcher.boundsCleared reason=$reason prev=$lastFocusGuardIconBounds")
        }
        lastFocusGuardIconBounds = null
        lastFocusGuardIconTimestamp = 0L
        lastFocusGuardPageIndicator = null
        missingFocusGuardSince = 0L
    }

    fun noteInteractionStarted() {
        missingFocusGuardSince = 0L
    }

    fun isIconSized(r: Rect, screenWidth: Int, screenHeight: Int): Boolean {
        if (r.width() <= 0 || r.height() <= 0 || screenWidth <= 0 || screenHeight <= 0) return false
        val minW = (screenWidth * 0.09f).toInt().coerceAtLeast(36)
        val minH = (screenHeight * 0.04f).toInt().coerceAtLeast(48)
        if (r.width() < minW || r.height() < minH) return false
        val screenArea = screenWidth.toLong() * screenHeight.toLong()
        val nodeArea = r.width().toLong() * r.height().toLong()
        return nodeArea <= (screenArea * 0.12) && r.width() < (screenWidth * 0.60) && r.height() < (screenHeight * 0.35)
    }

    fun isCachedBoundsFresh(nowRealtime: Long): Boolean =
        lastFocusGuardIconBounds != null && (nowRealtime - lastFocusGuardIconTimestamp < ICON_CACHE_TTL_MS)

    fun refreshFocusGuardDesktopBounds(
        rootNode: AccessibilityNodeInfo?,
        screenWidth: Int,
        screenHeight: Int,
        nowRealtime: Long,
        allowOverwrite: Boolean = true
    ) {
        if (rootNode == null || !allowOverwrite) return
        val snapshot = LauncherNodeSnapshotMapper.toSnapshot(rootNode)
        refreshFocusGuardDesktopBoundsFromSnapshot(snapshot, screenWidth, screenHeight, nowRealtime, allowOverwrite)
    }

    internal fun refreshFocusGuardDesktopBoundsFromSnapshot(
        rootSnapshot: LauncherNodeSnapshot?,
        screenWidth: Int,
        screenHeight: Int,
        nowRealtime: Long,
        allowOverwrite: Boolean = true,
        density: Float = 1f
    ): Boolean {
        if (rootSnapshot == null || !allowOverwrite) return false
        var foundBounds: Rect? = null
        var desktopIconCount = 0
        var pageIndicator: String? = null
        var slotOccupiedByOther = false
        val cachedSlot = lastFocusGuardIconBounds?.let { LauncherBounds(it.left, it.top, it.right, it.bottom) }

        LauncherNodeTreeOps.visit(rootSnapshot, SLOT_SCAN_NODE_LIMIT) { node ->
            val text = node.text?.trim().orEmpty()
            val desc = node.contentDescription?.trim().orEmpty()
            if (pageIndicator == null && isPageIndicatorNode(node.viewId, text, desc)) {
                pageIndicator = (text.ifBlank { desc }).substringBefore(',').trim()
            }
            val b = node.bounds
            val r = Rect(b.left, b.top, b.right, b.bottom)
            if (isIconSized(r, screenWidth, screenHeight) && (text.isNotBlank() || desc.isNotBlank())) {
                val isFg = isFocusGuardLabelMatch(text, desc)
                if (isFg) {
                    if (foundBounds == null) foundBounds = r
                } else if (!LauncherPopupNodeMatcher.isPopupActionText("$text $desc")) {
                    desktopIconCount++
                    if (cachedSlot != null && LauncherPopupNodeMatcher.boundsMatchesSlot(b, cachedSlot, density)) {
                        slotOccupiedByOther = true
                    }
                }
            }
        }
        if (foundBounds != null) {
            missingFocusGuardSince = 0L
            lastFocusGuardPageIndicator = pageIndicator
            recordRefreshedBounds(foundBounds!!, nowRealtime)
            return true
        }
        if (lastFocusGuardIconBounds != null && desktopIconCount >= 2) {
            when {
                pageIndicator != null && lastFocusGuardPageIndicator != null && pageIndicator != lastFocusGuardPageIndicator ->
                    clearCachedBounds("pageChanged:$pageIndicator")
                slotOccupiedByOther ->
                    clearCachedBounds("slotOccupiedByOther")
                missingFocusGuardSince == 0L ->
                    missingFocusGuardSince = nowRealtime
                nowRealtime - missingFocusGuardSince >= 300L ->
                    clearCachedBounds("settledWithoutFg")
            }
        }
        return false
    }

    private fun isPageIndicatorNode(viewId: String?, text: String, desc: String): Boolean {
        if (viewId?.contains("page_indicator", ignoreCase = true) == true ||
            viewId?.contains("workspace_indicator", ignoreCase = true) == true
        ) {
            return text.isNotBlank() || desc.isNotBlank()
        }
        val combined = "$text $desc".lowercase()
        return combined.contains("page ") && combined.contains(" of ")
    }

    private fun recordRefreshedBounds(foundBounds: Rect, nowRealtime: Long) {
        val changed = lastFocusGuardIconBounds != foundBounds
        lastFocusGuardIconBounds = foundBounds
        lastFocusGuardIconTimestamp = nowRealtime
        if (changed && BuildConfig.DEBUG) {
            Log.d(TAG, "Refreshed lastFocusGuardIconBounds: $foundBounds at $nowRealtime")
            DebugTraceLog.d("Launcher.bounds rect=$foundBounds")
        }
    }

    private fun isFocusGuardLabelMatch(text: String, desc: String): Boolean =
        text.equals("FocusGuard", ignoreCase = true) ||
            desc.equals("FocusGuard", ignoreCase = true) ||
            desc.startsWith("FocusGuard,", ignoreCase = true)

    internal fun isFocusGuardSlotCurrentlyOccupied(rootSnapshot: LauncherNodeSnapshot?, density: Float = 1f): Boolean {
        val icon = lastFocusGuardIconBounds ?: return false
        if (rootSnapshot == null) return false
        val slotBounds = LauncherBounds(icon.left, icon.top, icon.right, icon.bottom)
        var occupied = false
        LauncherNodeTreeOps.visit(rootSnapshot, SLOT_SCAN_NODE_LIMIT) { node ->
            if (!occupied && (!node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank())) {
                if (LauncherPopupNodeMatcher.boundsMatchesSlot(node.bounds, slotBounds, density)) {
                    occupied = true
                }
            }
        }
        return occupied
    }

    @JvmOverloads
    fun resolve(
        e: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo?,
        screenWidth: Int,
        screenHeight: Int,
        nowRealtime: Long,
        allowRefreshBounds: Boolean = true
    ): LauncherTarget {
        refreshFocusGuardDesktopBounds(rootNode, screenWidth, screenHeight, nowRealtime, allowRefreshBounds)

        val isBoundsFresh = isCachedBoundsFresh(nowRealtime)
        val sourceNode = try { e.source } catch (_: Exception) { null }

        var iconNode: AccessibilityNodeInfo? = null
        var iconBounds = Rect()
        var curr: AccessibilityNodeInfo? = sourceNode
        var depth = 0
        while (curr != null && depth < 5) {
            val r = Rect().also { curr.getBoundsInScreen(it) }
            if (isIconSized(r, screenWidth, screenHeight)) {
                iconNode = curr
                iconBounds = r
                break
            }
            val parent = try { curr.parent } catch (_: Exception) { null }
            if (curr != sourceNode) SafeNodeUtils.safeRecycle(curr)
            curr = parent
            depth++
        }

        if (iconNode != null) {
            val extractedText = extractNodeTextUpToDepth(iconNode, 2).trim().lowercase()
            if (extractedText.contains("focusguard") ||
                extractedText.contains(BuildConfig.APPLICATION_ID) ||
                extractedText.contains("com.focusguard.app")
            ) {
                recycleNodeRefs(iconNode, curr, sourceNode)
                return LauncherTarget.FOCUSGUARD
            }
            val cached = lastFocusGuardIconBounds
            if (isBoundsFresh && cached != null && cached.contains(iconBounds.centerX(), iconBounds.centerY())) {
                recycleNodeRefs(iconNode, curr, sourceNode)
                return LauncherTarget.FOCUSGUARD
            }
            if (extractedText.isNotBlank()) {
                recycleNodeRefs(iconNode, curr, sourceNode)
                return LauncherTarget.OTHER
            }
            SafeNodeUtils.safeRecycle(iconNode)
            if (curr != null && curr != iconNode && curr != sourceNode) SafeNodeUtils.safeRecycle(curr)
        }

        val eventTexts = e.text.map { it.toString().trim().lowercase() }
        val eventDesc = e.contentDescription?.toString()?.trim()?.lowercase() ?: ""
        SafeNodeUtils.safeRecycle(sourceNode)

        val hasFgText = eventTexts.any {
            it == "focusguard" || it.contains(BuildConfig.APPLICATION_ID) || it.contains("com.focusguard.app")
        } || eventDesc == "focusguard" ||
            eventDesc.contains(BuildConfig.APPLICATION_ID) ||
            eventDesc.contains("com.focusguard.app")
        if (hasFgText) return LauncherTarget.FOCUSGUARD

        val hasOtherText = eventTexts.any { it.isNotBlank() && !it.contains("focusguard") } ||
            (eventDesc.isNotBlank() && !eventDesc.contains("focusguard"))
        return if (hasOtherText) LauncherTarget.OTHER else LauncherTarget.UNKNOWN
    }

    private fun recycleNodeRefs(iconNode: AccessibilityNodeInfo, curr: AccessibilityNodeInfo?, sourceNode: AccessibilityNodeInfo?) {
        SafeNodeUtils.safeRecycle(iconNode)
        if (curr != null && curr != iconNode && curr != sourceNode) SafeNodeUtils.safeRecycle(curr)
        SafeNodeUtils.safeRecycle(sourceNode)
    }

    private fun extractNodeTextUpToDepth(node: AccessibilityNodeInfo, maxDepth: Int): String {
        val sb = StringBuilder()
        fun traverse(curr: AccessibilityNodeInfo, currentDepth: Int) {
            curr.text?.toString()?.takeIf { it.isNotBlank() }?.let { sb.append(it).append(' ') }
            curr.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { sb.append(it).append(' ') }
            if (currentDepth < maxDepth) {
                for (i in 0 until curr.childCount) {
                    try { curr.getChild(i) } catch (_: Exception) { null }?.let { child ->
                        traverse(child, currentDepth + 1)
                        SafeNodeUtils.safeRecycle(child)
                    }
                }
            }
        }
        traverse(node, 0)
        return sb.toString()
    }
}
