package com.focusguard.app.blockers

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.core.common.constants.OemPackages
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.ClonerDetectionSource
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.usage.ScheduleEvaluator
import com.focusguard.app.utils.SafeNodeUtils

/**
 * MultiWindowGuard:
 * Intercepts Split-Screen, Vivo Freeform / Pop-Up Floating Windows, and Picture-in-Picture bypass attempts.
 *
 * Iterates [AccessibilityService.getWindows] instead of relying solely on `rootInActiveWindow`
 * so blocked apps, schedules, time limits, cloners, and Deep Focus violations are caught even when
 * touch focus is held by the other pane, background launcher, or another app.
 */
object MultiWindowGuard {
    private const val TAG = "MultiWindowGuard"
    private const val MIN_FLOATING_WINDOW_PX = 200

    data class ActiveAppWindow(
        val packageName: String,
        val rootNode: AccessibilityNodeInfo,
        val isSplitOrFloating: Boolean,
        val isFocused: Boolean
    )

    internal fun isMultiWindowBounds(winW: Int, winH: Int, screenW: Int, screenH: Int): Boolean {
        if (screenW <= 0 || screenH <= 0) return false
        if (winW < MIN_FLOATING_WINDOW_PX || winH < MIN_FLOATING_WINDOW_PX) return false
        return winW < (screenW * 0.88f) || winH < (screenH * 0.76f)
    }

    fun isMultiWindowOrFloatingActive(service: AccessibilityService): Boolean {
        val windows = try {
            service.windows
        } catch (_: Exception) {
            null
        } ?: return false
        val dm = service.resources.displayMetrics
        val ownPkg = service.packageName
        val distinctPkgs = HashSet<String>()
        val rect = Rect()

        for (w in windows) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val parent = try { w.parent } catch (_: Exception) { null }
            if (parent != null) continue
            if (hasPipFlag(w)) return true
            val root = try { w.root } catch (_: Exception) { null } ?: continue
            val pkg = try { root.packageName?.toString() } catch (_: Exception) { null }
            SafeNodeUtils.safeRecycle(root)
            if (pkg.isNullOrBlank() || isSkippableWindowPackage(pkg, ownPkg)) continue
            distinctPkgs.add(pkg.lowercase())
            if (distinctPkgs.size >= 2) return true
            try {
                w.getBoundsInScreen(rect)
                if (isMultiWindowBounds(rect.width(), rect.height(), dm.widthPixels, dm.heightPixels)) {
                    return true
                }
            } catch (_: Exception) {
            }
        }
        return false
    }

    /**
     * Scans visible top-level `TYPE_APPLICATION` windows and returns each non-self window with its
     * dedicated [AccessibilityNodeInfo] root. Callers MUST recycle every returned `rootNode`.
     */
    fun getActiveAppWindows(service: AccessibilityService): List<ActiveAppWindow> {
        val windows = try {
            service.windows
        } catch (_: Exception) {
            return emptyList()
        } ?: return emptyList()
        val dm = service.resources.displayMetrics
        val ownPkg = service.packageName
        val appWindows = ArrayList<AccessibilityWindowInfo>(4)
        val distinctPkgs = HashSet<String>()
        var hasFloatingOrPip = false
        val rect = Rect()

        for (w in windows) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val parent = try { w.parent } catch (_: Exception) { null }
            if (parent != null) continue
            appWindows.add(w)
            if (hasPipFlag(w)) hasFloatingOrPip = true
        }
        if (appWindows.isEmpty()) return emptyList()

        val candidates = ArrayList<ActiveAppWindow>(appWindows.size)
        for (w in appWindows) {
            val root = try { w.root } catch (_: Exception) { null } ?: continue
            val pkg = try { root.packageName?.toString() } catch (_: Exception) { null }
            if (pkg.isNullOrBlank() || isOwnPackage(pkg, ownPkg)) {
                SafeNodeUtils.safeRecycle(root)
                continue
            }
            val lower = pkg.lowercase()
            if (lower == OemPackages.SYSTEM_UI || lower == "android") {
                SafeNodeUtils.safeRecycle(root)
                continue
            }
            if (!isSkippableWindowPackage(pkg, ownPkg)) {
                distinctPkgs.add(lower)
                try {
                    w.getBoundsInScreen(rect)
                    if (isMultiWindowBounds(rect.width(), rect.height(), dm.widthPixels, dm.heightPixels)) {
                        hasFloatingOrPip = true
                    }
                } catch (_: Exception) {
                }
            }
            candidates.add(
                ActiveAppWindow(
                    packageName = pkg,
                    rootNode = root,
                    isSplitOrFloating = hasFloatingOrPip || hasPipFlag(w),
                    isFocused = try { w.isFocused || w.isActive } catch (_: Exception) { false }
                )
            )
        }

        val multiActive = distinctPkgs.size >= 2 || hasFloatingOrPip
        return if (!multiActive) {
            candidates
        } else {
            candidates.map { it.copy(isSplitOrFloating = true) }
        }
    }

    fun checkAndInterceptMultiWindow(
        service: AccessibilityService,
        repository: FocusGuardRepository,
        sessionBlockManager: SessionBlockManager,
        appLabelProvider: (String) -> String = { it },
        scheduleEvaluator: ScheduleEvaluator? = null,
        onIntercept: (BlockReason) -> Unit
    ): Boolean {
        val windows = try {
            service.windows
        } catch (e: Exception) {
            Log.w(TAG, "Unable to retrieve windows tree: ${e.message}")
            null
        } ?: return false

        val dm = service.resources.displayMetrics
        val rect = Rect()
        val applicationWindows = ArrayList<AccessibilityWindowInfo>(4)
        var hasPip = false
        var hasFloatingBounds = false
        for (w in windows) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            applicationWindows.add(w)
            if (hasPipFlag(w)) hasPip = true
        }

        val ownPkg = service.packageName
        val isSessionActive = sessionBlockManager.isSessionCurrentlyActive()
        val distinctAppPackages = HashSet<String>()
        for (w in applicationWindows) {
            val parent = try { w.parent } catch (_: Exception) { null }
            if (parent != null) continue
            val rootNode = try { w.root } catch (_: Exception) { null }
            val pkg = try { rootNode?.packageName?.toString() } catch (_: Exception) { null }
            SafeNodeUtils.safeRecycle(rootNode)
            if (pkg.isNullOrBlank()) continue
            if (isSkippableWindowPackage(pkg, ownPkg, includeOwnPkgAsSplitPeer = isSessionActive)) continue
            distinctAppPackages.add(pkg.lowercase())
            try {
                w.getBoundsInScreen(rect)
                if (isMultiWindowBounds(rect.width(), rect.height(), dm.widthPixels, dm.heightPixels)) {
                    hasFloatingBounds = true
                }
            } catch (_: Exception) {
            }
        }

        val isMultiWindowActive = distinctAppPackages.size >= 2 || hasPip || hasFloatingBounds
        if (!isMultiWindowActive) return false

        val activeSchedules = scheduleEvaluator?.let { repository.getFastActiveSchedules() }.orEmpty()

        for (window in applicationWindows) {
            if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val rootNode = try { window.root } catch (_: Exception) { null } ?: continue
            try {
                val pkg = rootNode.packageName?.toString() ?: continue
                if (isOwnPackage(pkg, ownPkg)) continue
                val lowerPkg = pkg.lowercase()
                if (lowerPkg == OemPackages.SYSTEM_UI || lowerPkg == "android") continue
                if (!isSessionActive && isLauncherPkg(lowerPkg)) continue

                if (isSessionActive && sessionBlockManager.isPackageBlockedInSession(pkg)) {
                    val remainingMs = sessionBlockManager.getRemainingTimeMillis().takeIf { it > 0L }
                    onIntercept(
                        BlockReason.DeepFocusOrLockdown(
                            sourceApp = TriggerAppInfo(pkg, appLabelProvider(pkg)),
                            remainingMillis = remainingMs,
                            inSplitScreen = true
                        )
                    )
                    return true
                }

                val isHardBlocked = repository.isFastBlockedApp(pkg)
                val isTimeLimitExceeded = repository.isFastTimeLimitExceeded(pkg)
                val scheduleBlock = if (activeSchedules.isNotEmpty()) {
                    scheduleEvaluator?.isBlockedBySchedule(pkg, activeSchedules)
                } else null
                if (isHardBlocked || isTimeLimitExceeded || scheduleBlock != null) {
                    val appInfo = TriggerAppInfo(pkg, appLabelProvider(pkg))
                    val blockReason = when {
                        scheduleBlock != null && !isHardBlocked -> BlockReason.ScheduleBlock(
                            sourceApp = appInfo,
                            scheduleName = scheduleBlock.scheduleTitle,
                            endsAtHour24 = scheduleBlock.endMinute / 60,
                            endsAtMinute = scheduleBlock.endMinute % 60,
                            inSplitScreen = true
                        )
                        isTimeLimitExceeded && !isHardBlocked -> BlockReason.TimeLimitReached(
                            sourceApp = appInfo,
                            limitMinutes = repository.getFastTimeLimits()[lowerPkg]?.dailyLimitMinutes ?: 0,
                            usedMinutes = null,
                            resetsAtEpochMs = 0L,
                            inSplitScreen = true
                        )
                        else -> BlockReason.HardBlockedApp(sourceApp = appInfo, inSplitScreen = true)
                    }
                    Log.w(TAG, "Multi-window bypass detected blocked app: $pkg (${blockReason.safeAuditSummary()})")
                    onIntercept(blockReason)
                    return true
                }

                val isProtectionActive = repository.isFastTimedLockActive() || repository.isFastUninstallProtectionEnabled()
                if ((isProtectionActive || isSessionActive) && repository.isFastAntiCloningShieldEnabled() && AntiClonerEngine.isClonerPackage(pkg)) {
                    onIntercept(
                        BlockReason.AntiCloner(
                            sourceApp = TriggerAppInfo(pkg, appLabelProvider(pkg)),
                            detectionSource = ClonerDetectionSource.SPLIT_SCREEN
                        )
                    )
                    return true
                }
            } finally {
                SafeNodeUtils.safeRecycle(rootNode)
            }
        }
        return false
    }

    private fun hasPipFlag(window: AccessibilityWindowInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                if (window.isInPictureInPictureMode) return true
            } catch (_: Exception) {
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val method = AccessibilityWindowInfo::class.java.getMethod("isInPictureInPicture")
                if (method.invoke(window) == true) return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    private fun isLauncherPkg(lower: String): Boolean =
        lower.contains("launcher") || lower.contains("quickstep") ||
            lower.contains("trebuchet") || lower == OemPackages.BBK_LAUNCHER

    private fun isOwnPackage(pkg: String, ownPkg: String): Boolean =
        pkg == ownPkg || pkg.startsWith(BuildConfig.APPLICATION_ID) || pkg.startsWith("com.focusguard.app")

    private fun isSkippableWindowPackage(
        pkg: String,
        ownPkg: String,
        includeOwnPkgAsSplitPeer: Boolean = false
    ): Boolean {
        val lower = pkg.lowercase()
        if (!includeOwnPkgAsSplitPeer && isOwnPackage(pkg, ownPkg)) return true
        if (lower == OemPackages.SYSTEM_UI || lower == "android") return true
        if (isLauncherPkg(lower)) return true
        if (lower.contains("inputmethod") || lower.contains("keyboard")) return true
        return false
    }
}
