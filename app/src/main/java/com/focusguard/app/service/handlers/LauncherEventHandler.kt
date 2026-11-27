package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.R
import com.focusguard.app.domain.policy.UninstallAttemptDecision
import com.focusguard.app.domain.usecase.ShouldBlockUninstallAttemptUseCase
import com.focusguard.app.overlay.manager.OverlayBlockType
import com.focusguard.app.service.FocusGuardAccessibilityService
import com.focusguard.app.utils.SafeNodeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:Launcher"
private const val LATCH_DURATION_MS = 2500L
private val RECHECK_STEP_DELAYS_MS = listOf(120L, 160L, 220L)

internal fun shouldBlockLauncherHideApps(target: LauncherTarget): Boolean =
    target == LauncherTarget.FOCUSGUARD

/**
 * Coordinates launcher interception across `rootInActiveWindow` and `service.windows`
 * with bounded event-driven re-checks for async popup inflation and slot vacation.
 */
@Singleton
class LauncherEventHandler @Inject constructor(
    private val targetResolver: LauncherTargetResolver,
    private val popupDetector: LauncherPopupDetector,
    private val attemptCoordinator: LauncherAttemptCoordinator,
    private val shouldBlockUninstallAttemptUseCase: ShouldBlockUninstallAttemptUseCase
) {
    var focusGuardLatchUntil: Long = 0L
        private set

    private val recheckScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var recheckJob: Job? = null

    fun cancelRecheck() {
        recheckJob?.cancel()
        recheckJob = null
    }

    fun processLauncherEvent(
        service: AccessibilityService,
        rootNode: AccessibilityNodeInfo?,
        e: AccessibilityEvent,
        pkg: String,
        className: String,
        protectionWanted: Boolean,
        nowRealtime: Long,
        onTriggerBlock: (sourcePackage: String, reason: String, blockType: OverlayBlockType, targetName: String, description: String) -> Unit,
        isDeviceAdminActive: Boolean = protectionWanted
    ): Boolean {
        val dm = service.resources.displayMetrics
        val extraRoots = popupDetector.collectAdditionalWindowRoots(service, rootNode, pkg)
        val allRoots = buildList { if (rootNode != null) add(rootNode); addAll(extraRoots) }
        try {
            val anyPopupOrDrag = popupDetector.hasAnyPopupOrDragActive(allRoots, className, dm.widthPixels, dm.heightPixels)
            val target = targetResolver.resolve(e, rootNode, dm.widthPixels, dm.heightPixels, nowRealtime, allowRefreshBounds = !anyPopupOrDrag)

            if (allRoots.any { popupDetector.isLauncherHideApps(className, it) } && shouldBlockLauncherHideApps(target)) {
                if (shouldBlockUninstallAttemptUseCase(isDeviceAdminActive, isLauncherHideAppsForFocusGuard = true) is UninstallAttemptDecision.Block) {
                    cancelRecheck()
                    onTriggerBlock(
                        pkg,
                        service.getString(R.string.launcher_hide_apps_reason),
                        OverlayBlockType.SETTINGS_TAMPER,
                        service.getString(R.string.launcher_hide_apps_target),
                        service.getString(R.string.launcher_hide_apps_description)
                    )
                }
                return true
            }

            if (e.eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED) {
                when (target) {
                    LauncherTarget.FOCUSGUARD -> {
                        if (shouldBlockUninstallAttemptUseCase(isDeviceAdminActive, isLauncherPopupForFocusGuard = true) is UninstallAttemptDecision.Block) {
                            focusGuardLatchUntil = nowRealtime + LATCH_DURATION_MS
                            cancelRecheck()
                            attemptCoordinator.handle(service, pkg, "Launcher Long-Press on FocusGuard", nowRealtime)
                        }
                        return true
                    }
                    LauncherTarget.OTHER -> {
                        focusGuardLatchUntil = 0L
                        cancelRecheck()
                        return true
                    }
                    LauncherTarget.UNKNOWN -> return true
                }
            }

            if (e.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
                if (target == LauncherTarget.OTHER) focusGuardLatchUntil = 0L
                if (handleShortcutActionClick(service, e, pkg, nowRealtime, isDeviceAdminActive)) return true
            }

            if (evaluateWindowsNow(service, rootNode, allRoots, className, pkg, target, dm.widthPixels, dm.heightPixels, dm.density, nowRealtime, isDeviceAdminActive)) {
                cancelRecheck()
                return true
            }

            val popupOpen = popupDetector.anyPopupActive(allRoots, dm.widthPixels, dm.heightPixels)
            val realDropOpen = popupDetector.anyRealDragTargetActive(allRoots, className)
            val slotMissing = targetResolver.isCachedBoundsFresh(nowRealtime) && rootNode != null &&
                !targetResolver.isFocusGuardSlotCurrentlyOccupied(rootNode, dm.density)
            if (protectionWanted && !attemptCoordinator.isOverlayShowing && target != LauncherTarget.OTHER && (popupOpen || realDropOpen || slotMissing)) {
                ensureBoundedRecheck(service, pkg, className, isDeviceAdminActive)
            } else if (!anyPopupOrDrag && targetResolver.isFocusGuardSlotCurrentlyOccupied(rootNode, dm.density)) {
                cancelRecheck()
                attemptCoordinator.onReturnedToIdle()
            }
            return true
        } finally {
            extraRoots.forEach { SafeNodeUtils.safeRecycle(it) }
        }
    }

    private fun handleShortcutActionClick(
        service: AccessibilityService,
        e: AccessibilityEvent,
        pkg: String,
        nowRealtime: Long,
        isDeviceAdminActive: Boolean
    ): Boolean {
        val clickedNode = try { e.source } catch (_: Exception) { null }
        val clickedText = "${e.text.joinToString(" ")} ${e.contentDescription?.toString().orEmpty()} ${clickedNode?.text?.toString().orEmpty()} ${clickedNode?.contentDescription?.toString().orEmpty()}".lowercase()
        val isTargetingFg = nowRealtime < focusGuardLatchUntil || popupDetector.isNodeAncestorFocusGuard(clickedNode)
        val isClone = popupDetector.isCloneClick(clickedText)
        val isUninstall = popupDetector.isUninstallClick(clickedText)
        SafeNodeUtils.safeRecycle(clickedNode)

        if (!isClone && !isUninstall) return false
        if (isTargetingFg && shouldBlockUninstallAttemptUseCase(isDeviceAdminActive, isLauncherPopupForFocusGuard = true) is UninstallAttemptDecision.Block) {
            focusGuardLatchUntil = 0L
            cancelRecheck()
            attemptCoordinator.handle(service, pkg, if (isClone) "Launcher Preemptive Clone Block" else "Launcher Preemptive Uninstall Block", nowRealtime)
        }
        return true
    }

    private fun evaluateWindowsNow(
        service: AccessibilityService,
        desktopRoot: AccessibilityNodeInfo?,
        allRoots: List<AccessibilityNodeInfo>,
        className: String,
        pkg: String,
        target: LauncherTarget,
        screenWidth: Int,
        screenHeight: Int,
        density: Float,
        nowRealtime: Long,
        isDeviceAdminActive: Boolean
    ): Boolean {
        val isLatchActive = nowRealtime < focusGuardLatchUntil
        for (candidateRoot in allRoots) {
            val popupAnchor = popupDetector.findActivePopupAnchor(candidateRoot, screenWidth, screenHeight) ?: continue
            val isFgPopup = popupDetector.isPopupForFocusGuard(desktopRoot ?: candidateRoot, popupAnchor, isLatchActive, nowRealtime, pkg, density)
            SafeNodeUtils.safeRecycle(popupAnchor)
            if (isFgPopup && shouldBlockUninstallAttemptUseCase(isDeviceAdminActive, isLauncherPopupForFocusGuard = true) is UninstallAttemptDecision.Block) {
                focusGuardLatchUntil = 0L
                if (BuildConfig.DEBUG) Log.d(TAG, "Blocked FocusGuard launcher popup (pkg=$pkg)")
                attemptCoordinator.handle(service, pkg, "Launcher Hold Reactive Block", nowRealtime)
                return true
            }
        }

        if (popupDetector.anyRealDragTargetActive(allRoots, className) &&
            popupDetector.isDragTargetingFocusGuard(desktopRoot ?: allRoots.firstOrNull(), target, isLatchActive, nowRealtime, density) &&
            shouldBlockUninstallAttemptUseCase(isDeviceAdminActive, isLauncherPopupForFocusGuard = true) is UninstallAttemptDecision.Block
        ) {
            focusGuardLatchUntil = 0L
            if (BuildConfig.DEBUG) Log.d(TAG, "Blocked drag-to-uninstall FocusGuard (pkg=$pkg)")
            attemptCoordinator.handle(service, pkg, "Launcher Drop-to-Uninstall FocusGuard", nowRealtime)
            return true
        }
        return false
    }

    private fun ensureBoundedRecheck(service: AccessibilityService, pkg: String, className: String, isDeviceAdminActive: Boolean) {
        if (recheckJob?.isActive == true) return
        recheckJob = recheckScope.launch {
            for (stepDelayMs in RECHECK_STEP_DELAYS_MS) {
                delay(stepDelayMs)
                if (!isActive || !FocusGuardAccessibilityService.isServiceRunning || attemptCoordinator.isOverlayShowing) return@launch
                val dm = service.resources.displayMetrics
                val desktopRoot = try { service.rootInActiveWindow } catch (_: Exception) { null }
                val activePkg = desktopRoot?.packageName?.toString()
                if (activePkg != null && activePkg != pkg) {
                    SafeNodeUtils.safeRecycle(desktopRoot)
                    return@launch
                }
                val extraRoots = popupDetector.collectAdditionalWindowRoots(service, desktopRoot, pkg)
                val allRoots = buildList { if (desktopRoot != null) add(desktopRoot); addAll(extraRoots) }
                try {
                    if (evaluateWindowsNow(service, desktopRoot, allRoots, className, pkg, LauncherTarget.UNKNOWN, dm.widthPixels, dm.heightPixels, dm.density, SystemClock.elapsedRealtime(), isDeviceAdminActive)) {
                        return@launch
                    }
                    if (!popupDetector.hasAnyPopupOrDragActive(allRoots, className, dm.widthPixels, dm.heightPixels) &&
                        targetResolver.isFocusGuardSlotCurrentlyOccupied(desktopRoot, dm.density)
                    ) {
                        attemptCoordinator.onReturnedToIdle()
                        return@launch
                    }
                } finally {
                    SafeNodeUtils.safeRecycle(desktopRoot)
                    extraRoots.forEach { SafeNodeUtils.safeRecycle(it) }
                }
            }
        }
    }
}
