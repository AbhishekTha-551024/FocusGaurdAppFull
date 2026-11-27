package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.service.utils.DebugTraceLog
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
    private var lastPopupSeedX: Int? = null
    private var lastPopupSeedY: Int? = null
    private var lastPopupSeedTimestamp: Long = 0L

    fun recordPopupSeedIfTiny(popupBounds: LauncherBounds, nowRealtime: Long) {
        if (nowRealtime <= 0L) return
        if (popupBounds.width in 0..24 && (popupBounds.left > 0 || popupBounds.top > 0)) {
            lastPopupSeedX = popupBounds.centerX
            lastPopupSeedY = popupBounds.centerY
            lastPopupSeedTimestamp = nowRealtime
        }
    }

    fun clearPopupSeed() {
        lastPopupSeedX = null
        lastPopupSeedY = null
        lastPopupSeedTimestamp = 0L
    }

    fun isLauncherHideApps(className: String, rootNode: AccessibilityNodeInfo?): Boolean {
        return hasHideAppsClassName(className) ||
            (rootNode != null && SafeNodeUtils.containsKeywords(
                rootNode,
                "Hide apps on Home and Apps screens", "Hide apps on Home",
                "Hide apps", "Hidden apps", "App hider", "Hide icons", "Private space"
            ))
    }

    internal fun isLauncherHideApps(className: String, rootSnapshot: LauncherNodeSnapshot?): Boolean {
        if (hasHideAppsClassName(className)) return true
        val rootText = rootSnapshot?.let { LauncherNodeTreeOps.extractSubtreeText(it) }.orEmpty()
        return rootText.isNotEmpty() && listOf(
            "hide apps on home and apps screens", "hide apps on home",
            "hide apps", "hidden apps", "app hider", "hide icons", "private space"
        ).any { rootText.contains(it) }
    }

    private fun hasHideAppsClassName(className: String): Boolean =
        className.contains("HideApp", ignoreCase = true) ||
            className.contains("AppHide", ignoreCase = true) ||
            className.contains("HiddenApp", ignoreCase = true) ||
            className.contains("PrivateSpace", ignoreCase = true)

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

    internal fun isPopupForFocusGuardSnapshot(
        desktopSnapshot: LauncherNodeSnapshot?,
        candidateSnapshot: LauncherNodeSnapshot,
        popupSnapshot: LauncherNodeSnapshot,
        isLatchActive: Boolean,
        nowRealtime: Long = 0L,
        launcherPackage: String? = null,
        density: Float = 1f
    ): Boolean {
        if (isLatchActive) return true
        val popupText = LauncherNodeTreeOps.extractSubtreeText(popupSnapshot)
        if (LauncherPopupNodeMatcher.containsFocusGuardToken(popupText)) return true
        val rootSnapshot = desktopSnapshot ?: candidateSnapshot
        val fgBounds = targetResolver.lastFocusGuardIconBounds?.let { LauncherBounds(it.left, it.top, it.right, it.bottom) }
        val isFresh = fgBounds != null && (nowRealtime == 0L || targetResolver.isCachedBoundsFresh(nowRealtime))
        recordPopupSeedIfTiny(popupSnapshot.bounds, nowRealtime)
        val hasFreshSeed = nowRealtime > 0L && (nowRealtime - lastPopupSeedTimestamp) in 0L..900L
        val seedX = if (hasFreshSeed) lastPopupSeedX else null
        val seedY = if (hasFreshSeed) lastPopupSeedY else null
        val res = LauncherPopupNodeMatcher.evaluatePopupMatch(
            root = rootSnapshot,
            popupNode = popupSnapshot,
            isLatchActive = false,
            cachedFgIconBounds = fgBounds,
            isCachedBoundsFresh = isFresh,
            launcherPackage = launcherPackage,
            density = density,
            seedCenterX = seedX,
            seedCenterY = seedY
        )
        if (res.matched && BuildConfig.DEBUG) {
            Log.d(TAG, "Popup matched FocusGuard (vacated/anchored)")
            DebugTraceLog.d(
                "Launcher.popupMatch branch=${res.branch} fg=$fgBounds fresh=$isFresh " +
                    "popup=${popupSnapshot.bounds} seed=($seedX,$seedY) slotOcc=${res.slotCheck?.isOccupied}"
            )
        }
        return res.matched
    }

    internal fun isDragTargetingFocusGuardSnapshot(
        desktopSnapshot: LauncherNodeSnapshot?,
        target: LauncherTarget,
        isLatchActive: Boolean,
        nowRealtime: Long,
        density: Float
    ): Boolean {
        if (isLatchActive || target == LauncherTarget.FOCUSGUARD) return true
        val rootSnapshot = desktopSnapshot ?: return false
        val fgRect = targetResolver.lastFocusGuardIconBounds ?: return false
        if (!targetResolver.isCachedBoundsFresh(nowRealtime)) return false
        val fgSlot = LauncherBounds(fgRect.left, fgRect.top, fgRect.right, fgRect.bottom)
        return !targetResolver.isFocusGuardSlotCurrentlyOccupied(rootSnapshot, density) &&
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
            if (window.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY ||
                window.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD
            ) {
                continue
            }
            val wRoot = try { window.root } catch (_: Exception) { null } ?: continue
            val wPkg = try { wRoot.packageName?.toString() } catch (_: Exception) { null }
            val isLauncherWindow = wPkg == launcherPkg ||
                wPkg?.contains("launcher", ignoreCase = true) == true ||
                wPkg?.contains("quickstep", ignoreCase = true) == true ||
                wPkg?.contains("trebuchet", ignoreCase = true) == true ||
                (wPkg.isNullOrBlank() && window.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION)
            if (wRoot != primaryRoot && wRoot.windowId != primaryRoot?.windowId && isLauncherWindow) {
                extra.add(wRoot)
            } else {
                SafeNodeUtils.safeRecycle(wRoot)
            }
        }
        return extra
    }

    internal fun anyPopupActiveInSnapshots(snapshots: List<LauncherNodeSnapshot>, screenW: Int, screenH: Int): Boolean =
        snapshots.any { LauncherPopupNodeMatcher.findPopupContainer(it, screenW, screenH) != null }

    internal fun anyRealDragTargetActiveInSnapshots(snapshots: List<LauncherNodeSnapshot>, className: String): Boolean =
        snapshots.any { LauncherPopupNodeMatcher.hasRealDragUninstallTarget(className, it) } ||
            (snapshots.isEmpty() && LauncherPopupNodeMatcher.hasRealDragUninstallTarget(className, null))

    internal fun hasAnyPopupOrDragActiveInSnapshots(
        snapshots: List<LauncherNodeSnapshot>,
        className: String,
        screenW: Int,
        screenH: Int
    ): Boolean = anyPopupActiveInSnapshots(snapshots, screenW, screenH) ||
        anyRealDragTargetActiveInSnapshots(snapshots, className) ||
        snapshots.any { LauncherPopupNodeMatcher.hasActiveDragIndicators(it) }
}
