package com.focusguard.app.service.handlers

import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.database.entity.EventType
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.overlay.manager.BlockOverlayManager
import com.focusguard.app.overlay.manager.BlockOverlayRequest
import com.focusguard.app.service.utils.PackageClassifier
import com.focusguard.app.service.utils.ServiceWindowActions
import com.focusguard.app.utils.LauncherDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val TAG = "FocusGuardService"

/**
 * Encapsulates overlay triggering, haptic feedback, force close / Home dispatch,
 * background process cleanup, and privacy-safe audit logging.
 */
class BlockTrigger(
    private val context: Context,
    private val repository: FocusGuardRepository,
    private val overlayManager: BlockOverlayManager,
    private val windowActions: ServiceWindowActions,
    private val foregroundSessionTracker: ForegroundSessionTracker,
    private val launcherDetector: LauncherDetector,
    private val sessionBlockManager: SessionBlockManager,
    private val scope: CoroutineScope,
    private val isDeviceAdminActive: () -> Boolean,
    private val isLauncherPackage: (String) -> Boolean,
    private val onUpdateLastBlockTimestamp: (Long) -> Unit,
    private val onUpdateLastOverlayDismiss: (timestamp: Long, pkg: String) -> Unit
) {
    fun triggerBlockWithHomeAlreadySent(reason: BlockReason) {
        val nowRealtime = SystemClock.elapsedRealtime()
        onUpdateLastBlockTimestamp(nowRealtime)
        val sourcePackage = reason.sourceApp?.packageName.orEmpty()
        val audit = reason.safeAuditSummary()
        Log.i(TAG, "TAMPER BLOCK (home pre-sent) $audit")

        val duration = repository.getFastBlockCountdownSeconds().coerceAtLeast(3)
        val customMessage = repository.getFastCustomBlockMessage().takeIf { it.isNotBlank() }
        overlayManager.currentPresetId = repository.getFastOverlayPresetId()
        overlayManager.currentDimAlpha = repository.getFastOverlayDimAlpha()

        val isProtectionActiveTb = isDeviceAdminActive() && repository.isFastUninstallProtectionEnabled()
        val isSessionActiveTb = sessionBlockManager.isSessionCurrentlyActive()
        val isSystemPkg = PackageClassifier.isSystemOrLauncherPackage(
            sourcePackage, launcherDetector, isProtectionActiveTb, isSessionActiveTb
        )

        overlayManager.showOverlay(
            BlockOverlayRequest(
                reason = reason,
                durationSeconds = duration,
                customMessage = customMessage,
                sendHomeOnDismiss = false,
                onAttached = {
                    if (!isSystemPkg && sourcePackage.isNotBlank()) {
                        killBackground(sourcePackage)
                    }
                },
                onDismissed = {
                    val dismissTime = SystemClock.elapsedRealtime()
                    onUpdateLastOverlayDismiss(dismissTime, sourcePackage)
                    Log.i(TAG, "Tamper overlay countdown ended -- $sourcePackage")
                }
            )
        )

        scope.launch {
            repository.logEvent(EventType.APP_BLOCKED, audit)
        }
    }

    fun triggerBlock(reason: BlockReason) {
        val nowRealtime = SystemClock.elapsedRealtime()
        val sourcePackage = reason.sourceApp?.packageName.orEmpty()
        val audit = reason.safeAuditSummary()
        onUpdateLastBlockTimestamp(nowRealtime)
        windowActions.triggerBlockHaptic()
        Log.i(TAG, "BLOCK triggered! $audit")

        if (sourcePackage.isNotBlank()) {
            foregroundSessionTracker.onAppBlocked(sourcePackage, nowRealtime)
        }

        val duration = if (reason is BlockReason.DeepFocusOrLockdown) {
            3
        } else {
            repository.getFastBlockCountdownSeconds().coerceAtLeast(3)
        }

        val customMessage = repository.getFastCustomBlockMessage().takeIf { it.isNotBlank() }
        overlayManager.currentPresetId = repository.getFastOverlayPresetId()
        overlayManager.currentDimAlpha = repository.getFastOverlayDimAlpha()

        val isLauncher = isLauncherPackage(sourcePackage)
        val isProtectionActiveSo = isDeviceAdminActive() && repository.isFastUninstallProtectionEnabled()
        val isSessionActiveSo = sessionBlockManager.isSessionCurrentlyActive()
        val isSystemPkg = PackageClassifier.isSystemOrLauncherPackage(
            sourcePackage, launcherDetector, isProtectionActiveSo, isSessionActiveSo
        )

        val steppedBackBeforeOverlay =
            shouldStepBackBeforeOverlaySurface(reason) && windowActions.stepBackBeforeOverlay(sourcePackage)
        if (steppedBackBeforeOverlay) {
            Log.i(TAG, "Pre-overlay BACK sent so $sourcePackage will not resume the blocked screen")
        }

        val exitsToHome = shouldExitToHomeAfterAttach(reason) && !isSystemPkg && !isLauncher
        val holdWhileForeground =
            shouldHoldWhileForeground(reason, exitsToHome) && sourcePackage.isNotBlank()

        overlayManager.showOverlay(
            BlockOverlayRequest(
                reason = reason,
                durationSeconds = duration,
                customMessage = customMessage,
                sendHomeOnDismiss = false,
                holdUntilForegroundChanges = holdWhileForeground,
                onAttached = {
                    if (exitsToHome) {
                        windowActions.forceCloseApp(sourcePackage, sendBack = false)
                    } else {
                        if (reason is BlockReason.DeepFocusOrLockdown && sessionBlockManager.isSessionCurrentlyActive()) {
                            windowActions.dismissUnauthorizedAppInDeepFocus(sourcePackage)
                            com.focusguard.app.feature.session.ui.SessionLockActivity.start(context)
                        }
                        if (!isSystemPkg && sourcePackage.isNotBlank()) {
                            killBackground(sourcePackage)
                        }
                    }
                },
                onDismissed = {
                    val dismissTime = SystemClock.elapsedRealtime()
                    val skipDismissCooldown = reason.shouldSkipDismissCooldown(holdWhileForeground)
                    if (!skipDismissCooldown) {
                        onUpdateLastOverlayDismiss(dismissTime, sourcePackage)
                    }
                    Log.i(TAG, "Overlay countdown ended -- $sourcePackage [isSystem=$isSystemPkg, held=$holdWhileForeground]")
                    if (reason is BlockReason.DeepFocusOrLockdown && sessionBlockManager.isSessionCurrentlyActive()) {
                        windowActions.dismissUnauthorizedAppInDeepFocus(sourcePackage)
                        com.focusguard.app.feature.session.ui.SessionLockActivity.start(context)
                    }
                    if (!isSystemPkg && sourcePackage.isNotBlank()) {
                        killBackground(sourcePackage)
                    }
                }
            )
        )

        scope.launch {
            repository.logEvent(EventType.APP_BLOCKED, audit)
        }
    }

    private fun killBackground(pkg: String) {
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.killBackgroundProcesses(pkg)
        } catch (e: Exception) {
            Log.e(TAG, "Error killing bg process for $pkg", e)
        }
    }

    internal companion object {
        internal fun shouldStepBackBeforeOverlaySurface(reason: BlockReason): Boolean =
            reason.shouldStepBackBeforeOverlay()

        internal fun shouldExitToHomeAfterAttach(reason: BlockReason): Boolean =
            reason.shouldExitToHomeAfterAttach()

        internal fun shouldHoldWhileForeground(
            reason: BlockReason,
            exitsToHome: Boolean
        ): Boolean = reason.shouldHoldWhileForeground(exitsToHome)
    }
}
