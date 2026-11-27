package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.utils.SafeNodeUtils
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:Launcher"

/**
 * Encapsulates launcher multi-window popup detection, shortcut click checks, and real
 * uninstall-drop target detection across launchers.
 */
@Singleton
class LauncherPopupDetector @Inject constructor(
    private val targetResolver: LauncherTargetResolver
) {

    fun isLauncherHideApps(className: String, rootNode: AccessibilityNodeInfo?): Boolean {
        return className.contains("HideApp", ignoreCase = true) ||
            className.contains("AppHide", ignoreCase = true) ||
            className.contains("HiddenApp", ignoreCase = true) ||
            className.contains("PrivateSpace", ignoreCase = true) ||
            (rootNode != null && SafeNodeUtils.containsKeywords(
                rootNode,
                "Hide apps on Home and Apps screens", "Hide apps on Home",
                "Hide apps", "Hidden apps", "App hider", "Hide icons", "Private space"
            ))
    }

    fun isCloneClick(text: String): Boolean {
        val lower = text.lowercase()
        return listOf(
            "app clone", "clone app", "clone", "cloner",
            "dual app", "twin app", "app twin", "multi-app", "द्वि-ऐप", "क्लोन"
        ).any { lower.contains(it) }
    }

    fun isUninstallClick(text: String): Boolean {
        val lower = text.lowercase()
        return listOf("uninstall", "delete", "remove", "अनइंस्टॉल", "desinstalar").any { lower.contains(it) }
    }

    fun isNodeAncestorFocusGuard(clickedNode: AccessibilityNodeInfo?): Boolean {
        var curr: AccessibilityNodeInfo? = clickedNode ?: return false
        var foundFg = false
        var depth = 0
        while (curr != null && depth < 5) {
            val text = "${curr.text?.toString().orEmpty()} ${curr.contentDescription?.toString().orEmpty()}"
            if (LauncherPopupNodeMatcher.containsFocusGuardToken(text)) {
                foundFg = true
                break
            }
            val parent = try { curr.parent } catch (_: Exception) { null }
            if (curr != clickedNode) SafeNodeUtils.safeRecycle(curr)
            curr = parent
            depth++
        }
        if (curr != null && curr != clickedNode) SafeNodeUtils.safeRecycle(curr)
        return foundFg
    }

    @JvmOverloads
    fun findActivePopupAnchor(
        rootNode: AccessibilityNodeInfo?,
        screenWidth: Int = 1080,
        screenHeight: Int = 2400
    ): AccessibilityNodeInfo? {
        if (rootNode == null) return null

        for (viewId in LauncherPopupNodeMatcher.POPUP_CONTAINER_VIEW_IDS) {
            val popupNodes = try { rootNode.findAccessibilityNodeInfosByViewId(viewId) } catch (_: Exception) { emptyList() }
            if (popupNodes.isNotEmpty()) {
                val anchor = popupNodes.first()
                for (i in 1 until popupNodes.size) SafeNodeUtils.safeRecycle(popupNodes[i])
                return anchor
            }
        }

        val actionTexts = listOf(
            "Uninstall", "Delete", "App info", "App clone", "Clone app",
            "Clone", "Remove", "अनइंस्टॉल", "ऐप जानकारी", "क्लोन",
            "Desinstalar", "Désinstaller", "Deinstallieren"
        )
        for (label in actionTexts) {
            val actionNodes = try { rootNode.findAccessibilityNodeInfosByText(label) } catch (_: Exception) { emptyList() }
            if (actionNodes.isNotEmpty()) {
                val leaf = actionNodes.first()
                for (i in 1 until actionNodes.size) SafeNodeUtils.safeRecycle(actionNodes[i])
                return liftToPopupContainer(leaf, screenWidth, screenHeight)
            }
        }
        return null
    }

    private fun liftToPopupContainer(leaf: AccessibilityNodeInfo, screenWidth: Int, screenHeight: Int): AccessibilityNodeInfo {
        var best = leaf
        var curr: AccessibilityNodeInfo? = try { leaf.parent } catch (_: Exception) { null }
        var depth = 0
        while (curr != null && depth < 5) {
            val r = Rect().also { curr.getBoundsInScreen(it) }
            val next = try { curr.parent } catch (_: Exception) { null }
            if (LauncherPopupNodeMatcher.isCompactPopupContainer(LauncherBounds(r.left, r.top, r.right, r.bottom), screenWidth, screenHeight)) {
                if (best != leaf) SafeNodeUtils.safeRecycle(best)
                best = curr
            } else {
                SafeNodeUtils.safeRecycle(curr)
            }
            curr = next
            depth++
        }
        if (best != leaf) SafeNodeUtils.safeRecycle(leaf)
        return best
    }

    @JvmOverloads
    fun isPopupForFocusGuard(
        rootNode: AccessibilityNodeInfo?,
        popupAnchorNode: AccessibilityNodeInfo?,
        isLatchActive: Boolean,
        nowRealtime: Long = 0L,
        launcherPackage: String? = null,
        density: Float = 1f
    ): Boolean {
        if (isLatchActive) return true
        if (popupAnchorNode == null) return false

        if (LauncherPopupNodeMatcher.containsFocusGuardToken(SafeNodeUtils.extractScreenTextFast(popupAnchorNode))) {
            return true
        }

        val rootSnapshot = LauncherNodeSnapshotMapper.toSnapshot(rootNode) ?: return false
        val popupSnapshot = LauncherNodeSnapshotMapper.toSnapshot(popupAnchorNode, maxNodes = 60) ?: return false
        val fgBounds = targetResolver.lastFocusGuardIconBounds?.let { LauncherBounds(it.left, it.top, it.right, it.bottom) }
        val isFresh = fgBounds != null && (nowRealtime == 0L || targetResolver.isCachedBoundsFresh(nowRealtime))
        return LauncherPopupNodeMatcher.isPopupForFocusGuard(
            root = rootSnapshot,
            popupNode = popupSnapshot,
            isLatchActive = false,
            cachedFgIconBounds = fgBounds,
            isCachedBoundsFresh = isFresh,
            launcherPackage = launcherPackage,
            density = density
        ).also { matched ->
            if (matched && BuildConfig.DEBUG) Log.d(TAG, "Popup matched FocusGuard (vacated/anchored)")
        }
    }

    fun isDragDropTarget(className: String, rootNode: AccessibilityNodeInfo?): Boolean =
        LauncherPopupNodeMatcher.hasRealDragUninstallTarget(className, LauncherNodeSnapshotMapper.toSnapshot(rootNode))

    fun hasActiveDragIndicators(rootNode: AccessibilityNodeInfo?): Boolean =
        LauncherPopupNodeMatcher.hasActiveDragIndicators(LauncherNodeSnapshotMapper.toSnapshot(rootNode))

    fun isDragTargetingFocusGuard(
        rootNode: AccessibilityNodeInfo?,
        target: LauncherTarget,
        isLatchActive: Boolean,
        nowRealtime: Long,
        density: Float
    ): Boolean {
        if (isLatchActive || target == LauncherTarget.FOCUSGUARD) return true
        val rootSnapshot = LauncherNodeSnapshotMapper.toSnapshot(rootNode) ?: return false
        val fgRect = targetResolver.lastFocusGuardIconBounds ?: return false
        if (!targetResolver.isCachedBoundsFresh(nowRealtime)) return false
        val fgSlot = LauncherBounds(fgRect.left, fgRect.top, fgRect.right, fgRect.bottom)
        return !targetResolver.isFocusGuardSlotCurrentlyOccupied(rootNode, density) &&
            !LauncherPopupNodeMatcher.isFocusGuardPresentElsewhere(rootSnapshot, fgSlot, density)
    }

    internal fun collectAdditionalWindowRoots(
        service: AccessibilityService,
        primaryRoot: AccessibilityNodeInfo?,
        launcherPkg: String
    ): List<AccessibilityNodeInfo> {
        val windows = try { service.windows } catch (_: Exception) { null } ?: return emptyList()
        val extra = mutableListOf<AccessibilityNodeInfo>()
        for (window in windows) {
            val wRoot = try { window.root } catch (_: Exception) { null } ?: continue
            val wPkg = try { wRoot.packageName?.toString() } catch (_: Exception) { null }
            val relevant = wPkg == launcherPkg ||
                wPkg?.contains("launcher", ignoreCase = true) == true ||
                wRoot.windowId != primaryRoot?.windowId
            if (wRoot != primaryRoot && relevant) extra.add(wRoot) else SafeNodeUtils.safeRecycle(wRoot)
        }
        return extra
    }

    internal fun anyPopupActive(roots: List<AccessibilityNodeInfo>, screenW: Int, screenH: Int): Boolean {
        for (r in roots) {
            findActivePopupAnchor(r, screenW, screenH)?.let {
                SafeNodeUtils.safeRecycle(it)
                return true
            }
        }
        return false
    }

    internal fun anyRealDragTargetActive(roots: List<AccessibilityNodeInfo>, className: String): Boolean =
        roots.any { isDragDropTarget(className, it) } || (roots.isEmpty() && isDragDropTarget(className, null))

    internal fun hasAnyPopupOrDragActive(
        roots: List<AccessibilityNodeInfo>,
        className: String,
        screenW: Int,
        screenH: Int
    ): Boolean = anyPopupActive(roots, screenW, screenH) ||
        anyRealDragTargetActive(roots, className) ||
        roots.any { hasActiveDragIndicators(it) }
}
