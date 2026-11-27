package com.focusguard.app.service.handlers

import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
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

    fun isIconSized(r: Rect, screenWidth: Int, screenHeight: Int): Boolean {
        if (r.width() <= 0 || r.height() <= 0) return false
        val screenArea = screenWidth.toLong() * screenHeight.toLong()
        if (screenArea <= 0L) return false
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
        val nodes = try { rootNode.findAccessibilityNodeInfosByText("FocusGuard") } catch (_: Exception) { emptyList() }
        for (node in nodes) {
            val text = (node.text?.toString() ?: "").trim()
            val desc = (node.contentDescription?.toString() ?: "").trim()
            if (text.equals("FocusGuard", ignoreCase = true) || desc.equals("FocusGuard", ignoreCase = true)) {
                val r = Rect()
                node.getBoundsInScreen(r)
                if (isIconSized(r, screenWidth, screenHeight)) {
                    lastFocusGuardIconBounds = r
                    lastFocusGuardIconTimestamp = nowRealtime
                    if (BuildConfig.DEBUG) Log.d(TAG, "Refreshed lastFocusGuardIconBounds: $r at $nowRealtime")
                    break
                }
            }
        }
        nodes.forEach { SafeNodeUtils.safeRecycle(it) }
    }

    fun isFocusGuardSlotCurrentlyOccupied(rootNode: AccessibilityNodeInfo?, density: Float = 1f): Boolean {
        val icon = lastFocusGuardIconBounds ?: return false
        return rootNode != null && isIconLabelOccupying(rootNode, icon, density)
    }

    @JvmOverloads
    fun isPopupAnchoredToFocusGuard(
        rootNode: AccessibilityNodeInfo,
        popupAnchor: AccessibilityNodeInfo,
        launcherPackage: String? = null,
        density: Float = 1f
    ): Boolean {
        val icon = lastFocusGuardIconBounds ?: return false
        val popup = Rect().also { popupAnchor.getBoundsInScreen(it) }
        if (popup.width() <= 0 || popup.height() <= 0) return false
        val profile = LauncherPopupAnchorPolicy.profileForPackage(launcherPackage) ?: LauncherPopupAnchorPolicy.VIVO_PROFILE
        if (!LauncherPopupAnchorPolicy.matches(
                popup.left, popup.top, popup.right, popup.bottom,
                icon.left, icon.top, icon.right, icon.bottom, profile
            )
        ) {
            return false
        }
        return !isIconLabelOccupying(rootNode, icon, density)
    }

    private fun isIconLabelOccupying(rootNode: AccessibilityNodeInfo, slot: Rect, density: Float): Boolean {
        val slotBounds = LauncherBounds(slot.left, slot.top, slot.right, slot.bottom)
        val pending = ArrayDeque<AccessibilityNodeInfo>().apply { addLast(rootNode) }
        val toRecycle = mutableListOf<AccessibilityNodeInfo>()
        var visited = 0
        var occupied = false
        while (pending.isNotEmpty()) {
            if (visited >= SLOT_SCAN_NODE_LIMIT) {
                occupied = true
                break
            }
            val node = pending.removeLast()
            visited++
            if (!node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank()) {
                val b = Rect().also { node.getBoundsInScreen(it) }
                if (LauncherPopupNodeMatcher.boundsMatchesSlot(LauncherBounds(b.left, b.top, b.right, b.bottom), slotBounds, density)) {
                    occupied = true
                    break
                }
            }
            for (i in 0 until node.childCount) {
                try { node.getChild(i) } catch (_: Exception) { null }?.let {
                    pending.addLast(it)
                    toRecycle.add(it)
                }
            }
        }
        toRecycle.forEach { SafeNodeUtils.safeRecycle(it) }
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
            if (extractedText.contains("focusguard") || extractedText.contains("com.focusguard.app")) {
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

        val hasFgText = eventTexts.any { it == "focusguard" || it.contains("com.focusguard.app") } ||
            eventDesc == "focusguard" || eventDesc.contains("com.focusguard.app")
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
