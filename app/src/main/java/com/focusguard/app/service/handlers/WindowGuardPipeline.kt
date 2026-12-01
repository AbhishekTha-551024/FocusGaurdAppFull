package com.focusguard.app.service.handlers

import android.util.Log
import com.focusguard.app.R
import com.focusguard.app.blockers.MultiWindowGuard
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.service.GuardTimestamps
import com.focusguard.app.service.utils.ServiceWindowActions
import com.focusguard.app.usage.ScheduleEvaluator

private const val TAG = "FocusGuardService"

/**
 * Executes window transitions and kiosk lockdown guard checks for [com.focusguard.app.service.FocusGuardAccessibilityService].
 */
class WindowGuardPipeline(
    private val host: SystemGuardHost,
    private val windowActions: ServiceWindowActions,
    private val repository: FocusGuardRepository,
    private val sessionBlockManager: SessionBlockManager,
    private val timestamps: GuardTimestamps,
    private val scheduleEvaluator: ScheduleEvaluator? = null
) {
    @Volatile
    private var lastSessionOverlayTimestamp: Long = 0L

    @Volatile
    private var lastSessionOverlayPackage: String = ""

    private fun buildAllowedAppsHint(): String {
        val ownPkg = host.context().packageName.lowercase()
        val packedCount = sessionBlockManager.suitcasePackages.count { it != ownPkg }
        return if (packedCount > 0) {
            host.context().getString(R.string.block_deep_focus_allowed_summary, packedCount)
        } else {
            host.context().getString(R.string.block_deep_focus_allowed_calls_only)
        }
    }

    private fun enforceDeepFocusBlock(sourcePkg: String, inSplitScreen: Boolean) {
        val nowRt = android.os.SystemClock.elapsedRealtime()
        val label = host.cachedAppLabel(sourcePkg).ifBlank {
            sourcePkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
        if (nowRt - lastSessionOverlayTimestamp > 2_800L ||
            (sourcePkg != lastSessionOverlayPackage && nowRt - lastSessionOverlayTimestamp > 700L)
        ) {
            lastSessionOverlayTimestamp = nowRt
            lastSessionOverlayPackage = sourcePkg
            host.triggerBlock(
                BlockReason.DeepFocusOrLockdown(
                    sourceApp = TriggerAppInfo(sourcePkg, label),
                    remainingMillis = sessionBlockManager.getRemainingTimeMillis().takeIf { it > 0L },
                    allowedAppsHint = buildAllowedAppsHint(),
                    inSplitScreen = inSplitScreen
                )
            )
        }
        if (nowRt - timestamps.lastDeepFocusReassertTimestamp > 700L) {
            timestamps.lastDeepFocusReassertTimestamp = nowRt
            com.focusguard.app.feature.session.ui.SessionLockActivity.start(host.context())
            windowActions.dismissUnauthorizedAppInDeepFocus(sourcePkg)
        }
    }

    private val multiWindowInterceptHandler: (BlockReason) -> Unit = { blockReason ->
        val srcPkg = blockReason.sourceApp?.packageName.orEmpty()
        if (sessionBlockManager.isSessionCurrentlyActive()) {
            enforceDeepFocusBlock(srcPkg, inSplitScreen = true)
        } else {
            host.triggerBlock(blockReason)
        }
    }

    fun process(
        pkg: String,
        isPackageChanged: Boolean,
        isWindowTransition: Boolean,
        nowRealtime: Long
    ): Boolean {
        if (isWindowTransition || isPackageChanged) {
            val isIntercepted = MultiWindowGuard.checkAndInterceptMultiWindow(
                service = host.service(),
                repository = repository,
                sessionBlockManager = sessionBlockManager,
                appLabelProvider = { host.cachedAppLabel(it) },
                scheduleEvaluator = scheduleEvaluator,
                onIntercept = multiWindowInterceptHandler
            )
            if (isIntercepted) return true
        }

        if (sessionBlockManager.isSessionCurrentlyActive() && pkg != "com.android.systemui") {
            val isBlockedInSession = sessionBlockManager.isPackageBlockedInSession(pkg)
            if (isBlockedInSession) {
                Log.w(TAG, "DEEP FOCUS INTERCEPT: Unauthorized app/launcher blocked: $pkg -> Mounting shield & reasserting Kiosk")
                enforceDeepFocusBlock(pkg, inSplitScreen = false)
                return true
            }
        }

        return false
    }
}
