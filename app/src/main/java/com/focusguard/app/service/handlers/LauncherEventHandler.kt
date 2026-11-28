package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.service.utils.DebugTraceLog
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.LauncherPopupAction
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.domain.policy.UninstallAttemptDecision
import com.focusguard.app.domain.usecase.ShouldBlockUninstallAttemptUseCase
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
        onTriggerBlock: (BlockReason) -> Unit,
        isDeviceAdminActive: Boolean = protectionWanted
    ): Boolean {
        if (attemptCoordinator.isAttaching && e.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            return true
        }
        val dm = service.resources.displayMetrics
        val rootPkg = try { rootNode?.packageName?.toString() } catch (_: Exception) { null }
        val isLauncherRoot = rootNode != null && (
            rootPkg.isNullOrBlank() ||
                (service as? FocusGuardAccessibilityService)?.isLauncherPackage(rootPkg) ?: (rootPkg == pkg)
            )
        val desktopRoot = if (isLauncherRoot) rootNode else null
        val extraRoots = popupDetector.collectAdditionalWindowRoots(service, desktopRoot, pkg)
        val allRoots = buildList { if (desktopRoot != null) add(desktopRoot); addAll(extraRoots) }
        try {
            val allSnapshots = allRoots.mapNotNull { LauncherNodeSnapshotMapper.toSnapshot(it) }
            val desktopSnapshot = allSnapshots.firstOrNull {
                LauncherPopupNodeMatcher.hasDesktopIcons(
                    it,
                    minIconWidth = (dm.widthPixels * 0.09f).toInt().coerceAtLeast(36),
                    minIconHeight = (dm.heightPixels * 0.04f).toInt().coerceAtLeast(48)
                )
            } ?: if (desktopRoot != null) allSnapshots.firstOrNull() else null
            val anyPopupOrDrag = popupDetector.hasAnyPopupOrDragActiveInSnapshots(
                allSnapshots,
                className,
                dm.widthPixels,
                dm.heightPixels
            )
            if (!anyPopupOrDrag) popupDetector.clearPopupSeed()
            if (!anyPopupOrDrag && isLauncherRoot) {
                targetResolver.refreshFocusGuardDesktopBoundsFromSnapshot(
                    desktopSnapshot,
                    dm.widthPixels,
                    dm.heightPixels,
                    nowRealtime,
                    allowOverwrite = true,
                    density = dm.density
                )
            }
            val target = targetResolver.resolve(
                e,
                desktopRoot,
                dm.widthPixels,
                dm.heightPixels,
                nowRealtime,
                allowRefreshBounds = false
            )

            if (allSnapshots.any { popupDetector.isLauncherHideApps(className, it) } && shouldBlockLauncherHideApps(target)) {
                if (shouldBlockUninstallAttemptUseCase(isDeviceAdminActive, isLauncherHideAppsForFocusGuard = true) is UninstallAttemptDecision.Block) {
                    cancelRecheck()
                    onTriggerBlock(BlockReason.SettingsTamper.HideAppsBlocked(launcherAppInfo(service, pkg), inSystemSettings = false))
                }
                return true
            }
            if (e.eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED) {
                targetResolver.noteInteractionStarted()
                when (target) {
                    LauncherTarget.FOCUSGUARD -> {
                        if (shouldBlockUninstallAttemptUseCase(isDeviceAdminActive, isLauncherPopupForFocusGuard = true) is UninstallAttemptDecision.Block) {
                            focusGuardLatchUntil = nowRealtime + LATCH_DURATION_MS
                            cancelRecheck()
                            attemptCoordinator.handle(service, pkg, BlockReason.UninstallProtection.LauncherLongPressPopup(launcherAppInfo(service, pkg), LauncherPopupAction.LONG_PRESS_MENU), nowRealtime)
                        }
                        return true
                    }
                    LauncherTarget.OTHER -> {
                        focusGuardLatchUntil = 0L
                        popupDetector.clearPopupSeed()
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

            if (evaluateSnapshotsNow(service, desktopSnapshot, allSnapshots, className, pkg, target, dm.widthPixels, dm.heightPixels, dm.density, nowRealtime, isDeviceAdminActive)) {
                cancelRecheck()
                return true
            }

            val popupOpen = popupDetector.anyPopupActiveInSnapshots(allSnapshots, dm.widthPixels, dm.heightPixels)
            val realDropOpen = popupDetector.anyRealDragTargetActiveInSnapshots(allSnapshots, className)
            val slotMissing = targetResolver.isCachedBoundsFresh(nowRealtime) && desktopSnapshot != null &&
                !targetResolver.isFocusGuardSlotCurrentlyOccupied(desktopSnapshot, dm.density)
            if (protectionWanted && !attemptCoordinator.isOverlayShowing && target != LauncherTarget.OTHER && (popupOpen || realDropOpen || slotMissing)) {
                ensureBoundedRecheck(service, pkg, className, isDeviceAdminActive)
            } else if (!anyPopupOrDrag && desktopSnapshot != null && targetResolver.isFocusGuardSlotCurrentlyOccupied(desktopSnapshot, dm.density)) {
                cancelRecheck()
                popupDetector.clearPopupSeed()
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
            attemptCoordinator.handle(
                service, pkg,
                BlockReason.UninstallProtection.LauncherLongPressPopup(
                    launcherAppInfo(service, pkg),
                    if (isClone) LauncherPopupAction.CLONE_SHORTCUT else LauncherPopupAction.UNINSTALL_SHORTCUT
                ),
                nowRealtime
            )
        }
        return true
    }

    private fun launcherAppInfo(service: AccessibilityService, pkg: String): TriggerAppInfo {
        val label = (service as? FocusGuardAccessibilityService)?.cachedAppLabel(pkg).orEmpty()
        return TriggerAppInfo(pkg, label)
    }

    private fun evaluateSnapshotsNow(
        service: AccessibilityService,
        desktopSnapshot: LauncherNodeSnapshot?,
        allSnapshots: List<LauncherNodeSnapshot>,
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
        for (candidateSnapshot in allSnapshots) {
            val popupSnapshot = LauncherPopupNodeMatcher.findPopupContainer(candidateSnapshot, screenWidth, screenHeight) ?: continue
            val isFgPopup = popupDetector.isPopupForFocusGuardSnapshot(
                desktopSnapshot,
                candidateSnapshot,
                popupSnapshot,
                isLatchActive,
                nowRealtime,
                pkg,
                density
            )
            if (isFgPopup && shouldBlockUninstallAttemptUseCase(isDeviceAdminActive, isLauncherPopupForFocusGuard = true) is UninstallAttemptDecision.Block) {
                focusGuardLatchUntil = 0L
                popupDetector.clearPopupSeed()
                if (BuildConfig.DEBUG) Log.d(TAG, "Blocked FocusGuard launcher popup (pkg=$pkg)")
                attemptCoordinator.handle(
                    service, pkg,
                    BlockReason.UninstallProtection.LauncherLongPressPopup(launcherAppInfo(service, pkg), LauncherPopupAction.LONG_PRESS_MENU),
                    nowRealtime
                )
                return true
            }
        }

        if (popupDetector.anyRealDragTargetActiveInSnapshots(allSnapshots, className) &&
            popupDetector.isDragTargetingFocusGuardSnapshot(desktopSnapshot ?: allSnapshots.firstOrNull(), target, isLatchActive, nowRealtime, density) &&
            shouldBlockUninstallAttemptUseCase(isDeviceAdminActive, isLauncherPopupForFocusGuard = true) is UninstallAttemptDecision.Block
        ) {
            focusGuardLatchUntil = 0L
            if (BuildConfig.DEBUG) Log.d(TAG, "Blocked drag-to-uninstall FocusGuard (pkg=$pkg)")
            attemptCoordinator.handle(
                service, pkg,
                BlockReason.UninstallProtection.LauncherDragUninstall(launcherAppInfo(service, pkg)),
                nowRealtime
            )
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
                val isLauncherActive = activePkg == null ||
                    (service as? FocusGuardAccessibilityService)?.isLauncherPackage(activePkg) ?: (activePkg == pkg)
                if (!isLauncherActive) {
                    SafeNodeUtils.safeRecycle(desktopRoot)
                    return@launch
                }
                val extraRoots = popupDetector.collectAdditionalWindowRoots(service, desktopRoot, pkg)
                val allRoots = buildList { if (desktopRoot != null) add(desktopRoot); addAll(extraRoots) }
                try {
                    val allSnapshots = allRoots.mapNotNull { LauncherNodeSnapshotMapper.toSnapshot(it) }
                    val desktopSnapshot = if (desktopRoot != null) allSnapshots.firstOrNull() else null
                    if (evaluateSnapshotsNow(service, desktopSnapshot, allSnapshots, className, pkg, LauncherTarget.UNKNOWN, dm.widthPixels, dm.heightPixels, dm.density, SystemClock.elapsedRealtime(), isDeviceAdminActive)) {
                        return@launch
                    }
                    if (!popupDetector.hasAnyPopupOrDragActiveInSnapshots(allSnapshots, className, dm.widthPixels, dm.heightPixels) &&
                        targetResolver.isFocusGuardSlotCurrentlyOccupied(desktopSnapshot, dm.density)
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
