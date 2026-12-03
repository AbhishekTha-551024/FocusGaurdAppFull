package com.focusguard.app.service.runtime

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.focusguard.app.blockers.MultiWindowGuard
import com.focusguard.app.core.common.constants.OemPackages
import com.focusguard.app.service.FocusGuardAccessibilityService
import com.focusguard.app.service.utils.PackageClassifier
import com.focusguard.app.utils.SafeNodeUtils

/**
 * Resolves exact per-window [AccessibilityNodeInfo] roots from [AccessibilityService.getWindows]
 * for Split-Screen, Vivo Freeform floating windows, and unfocused peer windows.
 */
internal object MultiWindowRouterHelper {
    private const val PEER_SCAN_INTERVAL_MS = 180L

    fun resolveWindowRootForEvent(
        service: FocusGuardAccessibilityService,
        e: AccessibilityEvent,
        expectedPkg: String,
        allowSystemWindows: Boolean = false
    ): AccessibilityNodeInfo? {
        val windows = try {
            service.windows
        } catch (_: Exception) {
            null
        }
        if (windows != null) {
            var matchedRoot: AccessibilityNodeInfo? = null
            val targetEventWindowId = e.windowId
            if (targetEventWindowId >= 0) {
                for (w in windows) {
                    if (w.id != targetEventWindowId) continue
                    val root = try { w.root } catch (_: Exception) { null } ?: break
                    val rootPkg = try { root.packageName?.toString() } catch (_: Exception) { null }
                    if (rootPkg.equals(expectedPkg, ignoreCase = true)) {
                        return root
                    }
                    SafeNodeUtils.safeRecycle(root)
                    break
                }
            }
            for (w in windows) {
                val validType = w.type == AccessibilityWindowInfo.TYPE_APPLICATION ||
                    (allowSystemWindows && w.type == AccessibilityWindowInfo.TYPE_SYSTEM)
                if (!validType) continue
                val root = try { w.root } catch (_: Exception) { null } ?: continue
                val rootPkg = try { root.packageName?.toString() } catch (_: Exception) { null }
                if (rootPkg.equals(expectedPkg, ignoreCase = true)) {
                    if (try { w.isFocused || w.isActive } catch (_: Exception) { false }) {
                        SafeNodeUtils.safeRecycle(matchedRoot)
                        return root
                    }
                    if (matchedRoot == null) {
                        matchedRoot = root
                        continue
                    }
                }
                SafeNodeUtils.safeRecycle(root)
            }
            if (matchedRoot != null) return matchedRoot
        }

        val activeRoot = try { service.currentRoot() } catch (_: Exception) { null }
        if (activeRoot != null) {
            val activePkg = try { activeRoot.packageName?.toString() } catch (_: Exception) { null }
            if (activePkg.isNullOrBlank() || activePkg.equals(expectedPkg, ignoreCase = true)) {
                return activeRoot
            }
            SafeNodeUtils.safeRecycle(activeRoot)
        }
        return try { e.source } catch (_: Exception) { null }
    }

    fun inspectPeerWindowsIfMultiWindow(
        service: FocusGuardAccessibilityService,
        runtime: ServiceRuntime,
        excludePkg: String?,
        nowRealtime: Long,
        protectionWanted: Boolean,
        isDeviceAdminCurrentlyActive: Boolean,
        isOnboardingDone: Boolean
    ): Boolean {
        if (runtime.deps.overlayManager.isOverlayShowing) return false
        if (nowRealtime - runtime.timestamps.lastMultiWindowPeerScanTimestamp < PEER_SCAN_INTERVAL_MS) {
            return false
        }
        val activeWindows = MultiWindowGuard.getActiveAppWindows(service)
        if (activeWindows.isEmpty()) return false

        val anyMultiWindow = activeWindows.any { it.isSplitOrFloating }
        if (!anyMultiWindow) {
            activeWindows.forEach { SafeNodeUtils.safeRecycle(it.rootNode) }
            return false
        }
        runtime.timestamps.lastMultiWindowPeerScanTimestamp = nowRealtime

        var intercepted = false
        try {
            for (win in activeWindows) {
                if (intercepted || !win.isSplitOrFloating) continue
                val pkg = win.packageName
                if (!excludePkg.isNullOrBlank() && pkg.equals(excludePkg, ignoreCase = true)) continue
                if (service.isLauncherPackage(pkg)) continue
                if (PackageClassifier.isKeyboardPackage(pkg)) continue
                val lower = pkg.lowercase()
                if (lower == OemPackages.SYSTEM_UI || lower == "android") continue

                if (PackageClassifier.isSettingsPackage(lower)) {
                    var tampered = false
                    runtime.deps.settingsEventHandler.processSettingsEvent(
                        service = service,
                        rootNode = win.rootNode,
                        e = null,
                        pkg = pkg,
                        className = win.rootNode.className?.toString().orEmpty(),
                        protectionWanted = protectionWanted,
                        isDeviceAdminCurrentlyActive = isDeviceAdminCurrentlyActive,
                        nowRealtime = nowRealtime,
                        getCachedAppLabel = { service.cachedAppLabel(it) },
                        onHandleSecurityTamper = { reason, toastMsg ->
                            tampered = true
                            service.handleSecurityTamper(reason, toastMsg)
                        },
                        isOnboardingComplete = isOnboardingDone,
                        isWithinEnableSettleWindow = nowRealtime < runtime.timestamps.enableSettleUntilElapsed,
                        onClearEnableSettleWindow = { runtime.timestamps.enableSettleUntilElapsed = 0L }
                    )
                    intercepted = tampered
                    continue
                }

                if (PackageClassifier.isSystemOrLauncherPackage(
                        pkg = pkg,
                        launcherDetector = runtime.deps.launcherDetector,
                        isProtectionActive = isDeviceAdminCurrentlyActive && protectionWanted,
                        isSessionActive = runtime.deps.sessionBlockManager.isSessionCurrentlyActive()
                    )
                ) continue

                intercepted = runtime.targetAppPipeline.processPeerWindow(
                    rootNode = win.rootNode,
                    pkg = pkg,
                    nowRealtime = nowRealtime,
                    protectionWanted = protectionWanted
                )
            }
        } finally {
            activeWindows.forEach { SafeNodeUtils.safeRecycle(it.rootNode) }
        }
        return intercepted
    }
}
