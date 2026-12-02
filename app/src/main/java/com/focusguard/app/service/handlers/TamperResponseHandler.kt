package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.util.Log
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.core.database.entity.EventType
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.service.utils.TamperCooldownDecision
import com.focusguard.app.service.utils.TamperResponse
import com.focusguard.app.service.utils.TamperResponsePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles security tamper interceptions (settings tamper, uninstaller protection, cloner bypass)
 * carried by strongly-typed [BlockReason] instances.
 */
@Singleton
class TamperResponseHandler internal constructor(
    private val nowElapsed: () -> Long,
    private val nowUptime: () -> Long,
    private val logInfo: (String) -> Unit,
    private val logWarn: (String) -> Unit,
    private val logError: (String, Throwable?) -> Unit,
    private val logTamperEvent: suspend (String) -> Unit
) {
    @Inject
    constructor(repository: FocusGuardRepository) : this(
        nowElapsed = { SystemClock.elapsedRealtime() },
        nowUptime = { SystemClock.uptimeMillis() },
        logInfo = { msg -> Log.i(TAG, msg) },
        logWarn = { msg -> Log.w(TAG, msg) },
        logError = { msg, t -> Log.e(TAG, msg, t) },
        logTamperEvent = { auditSummary ->
            repository.logEvent(EventType.APP_BLOCKED, "[SETTINGS_TAMPER] $auditSummary")
        }
    )

    fun handleSecurityTamper(
        reason: BlockReason,
        toastMessage: String,
        isOemScanWindowActive: () -> Boolean,
        onUpdateLastBlockTimestamp: (Long) -> Unit,
        triggerBlockHaptic: () -> Unit,
        showHudToast: (String) -> Unit,
        sendGlobalAction: (Int) -> Boolean,
        launchHomeIntent: () -> Unit,
        onTriggerBlockWithHomeAlreadySent: (BlockReason) -> Unit,
        scope: CoroutineScope,
        isTamperInFlight: () -> Boolean = { false },
        lastTamperElapsed: () -> Long = { -1L },
        onMarkTamperStarted: (Long) -> Unit = {},
        onCancelPendingSettings: () -> Unit = {}
    ): Job? {
        val pkg = reason.sourceApp?.packageName.orEmpty()
        val response = TamperResponsePolicy.decide(
            isOemScanWindowActive = isOemScanWindowActive(),
            isExemptFromSuppression = TamperResponsePolicy.isExemptFromSuppression(reason),
            isSelfA11yProtection = TamperResponsePolicy.isSelfA11yProtectionTamper(reason)
        )

        val auditSummary = reason.safeAuditSummary()
        if (response == TamperResponse.SILENT) {
            logInfo("handleSecurityTamper SUPPRESSED during OEM security scan window ($auditSummary)")
            return null
        }

        val nowRealtime = nowElapsed()
        if (response == TamperResponse.CONTEST_WITHOUT_NAVIGATING) {
            onUpdateLastBlockTimestamp(nowRealtime)
            triggerHapticSafe(triggerBlockHaptic)
            logWarn("SECURITY TAMPER INTERCEPTED: $auditSummary")
            showHudToastSafe(showHudToast, toastMessage)
            logWarn("OEM scan window active: contested without global action ($auditSummary)")
            logTamper(scope, auditSummary)
            return null
        }

        val isSettingsPopBeforeHome = TamperResponsePolicy.shouldPopBeforeHome(reason, pkg)
        if (isSettingsPopBeforeHome) {
            val entryDecision = TamperResponsePolicy.evaluateTamperEntry(
                isInFlight = isTamperInFlight(),
                lastTamperElapsed = lastTamperElapsed(),
                nowElapsed = nowRealtime
            )
            if (entryDecision != TamperCooldownDecision.PROCEED) {
                logInfo("handleSecurityTamper skipped ($entryDecision): $auditSummary")
                return null
            }
            onMarkTamperStarted(nowRealtime)
        } else {
            onCancelPendingSettings()
        }

        onUpdateLastBlockTimestamp(nowRealtime)
        triggerHapticSafe(triggerBlockHaptic)
        logWarn("SECURITY TAMPER INTERCEPTED: $auditSummary")
        showHudToastSafe(showHudToast, toastMessage)

        sendActionSafe(sendGlobalAction, AccessibilityService.GLOBAL_ACTION_BACK)

        val job = if (isSettingsPopBeforeHome) {
            scope.launch {
                delay(Timings.SETTINGS_TAMPER_BACK_TO_HOME_DELAY_MS)
                dispatchHomeNavigation(sendGlobalAction, launchHomeIntent, fallbackOnlyWhenRefused = true)
                delayAndMountOverlay(reason, onTriggerBlockWithHomeAlreadySent)
            }
        } else {
            dispatchHomeNavigation(sendGlobalAction, launchHomeIntent, fallbackOnlyWhenRefused = false)
            scope.launch {
                delayAndMountOverlay(reason, onTriggerBlockWithHomeAlreadySent)
            }
        }

        logTamper(scope, auditSummary)
        return job
    }

    private fun dispatchHomeNavigation(
        sendGlobalAction: (Int) -> Boolean,
        launchHomeIntent: () -> Unit,
        fallbackOnlyWhenRefused: Boolean
    ) {
        val homeSent = sendActionSafe(sendGlobalAction, AccessibilityService.GLOBAL_ACTION_HOME)
        if (!homeSent) {
            logWarn("HOME refused by navigation budget; dispatching fallback home intent.")
        }
        if (!homeSent || !fallbackOnlyWhenRefused) {
            try {
                launchHomeIntent()
            } catch (e: Exception) {
                logError("Failed to launch home intent on security tamper", e)
            }
        }
    }

    private suspend fun delayAndMountOverlay(
        reason: BlockReason,
        onTriggerBlockWithHomeAlreadySent: (BlockReason) -> Unit
    ) {
        val postedElapsed = nowElapsed()
        val postedUptime = nowUptime()
        delay(Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS)
        val elapsedDelta = nowElapsed() - postedElapsed
        val uptimeDelta = nowUptime() - postedUptime
        if (elapsedDelta > Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS + 250L) {
            logWarn(
                "MAIN_LOOPER_LAG tamper overlay delay=${elapsedDelta}ms " +
                    "(uptimeDelta=${uptimeDelta}ms, expected=${Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS}ms)"
            )
        }
        try {
            onTriggerBlockWithHomeAlreadySent(reason)
        } catch (e: Exception) {
            logError("Failed to trigger block overlay after tamper HOME", e)
        }
    }

    private fun triggerHapticSafe(triggerBlockHaptic: () -> Unit) {
        try {
            triggerBlockHaptic()
        } catch (e: Exception) {
            logError("Failed to trigger tamper haptic", e)
        }
    }

    private fun sendActionSafe(sendGlobalAction: (Int) -> Boolean, action: Int): Boolean = try {
        sendGlobalAction(action)
    } catch (e: Exception) {
        logError("Failed global action $action on security tamper", e)
        false
    }

    private fun showHudToastSafe(showHudToast: (String) -> Unit, toastMessage: String) {
        try {
            showHudToast(toastMessage)
        } catch (e: Exception) {
            logError("Failed to show tamper toast", e)
        }
    }

    private fun logTamper(scope: CoroutineScope, auditSummary: String) {
        scope.launch {
            logTamperEvent(auditSummary)
        }
    }

    companion object {
        private const val TAG = "FocusGuardService"
    }
}
