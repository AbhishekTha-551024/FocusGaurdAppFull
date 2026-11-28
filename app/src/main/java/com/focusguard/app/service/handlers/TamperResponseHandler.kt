package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.util.Log
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.core.database.entity.EventType
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.service.utils.PackageClassifier
import com.focusguard.app.service.utils.TamperResponse
import com.focusguard.app.service.utils.TamperResponsePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles security tamper interceptions (settings tamper, uninstaller protection, cloner bypass)
 * carried by strongly-typed [BlockReason] instances.
 */
@Singleton
class TamperResponseHandler @Inject constructor(
    private val repository: FocusGuardRepository
) {
    fun handleSecurityTamper(
        reason: BlockReason,
        toastMessage: String,
        isOemScanWindowActive: () -> Boolean,
        onUpdateLastBlockTimestamp: (Long) -> Unit,
        triggerBlockHaptic: () -> Unit,
        showHudToast: (String) -> Unit,
        sendGlobalAction: (Int) -> Boolean,
        launchHomeIntent: () -> Unit,
        postDelayed: (delayMs: Long, action: () -> Unit) -> Unit,
        onTriggerBlockWithHomeAlreadySent: (BlockReason) -> Unit,
        scope: CoroutineScope
    ) {
        val pkg = reason.sourceApp?.packageName.orEmpty()
        val response = TamperResponsePolicy.decide(
            isOemScanWindowActive = isOemScanWindowActive(),
            isExemptFromSuppression = TamperResponsePolicy.isExemptFromSuppression(reason),
            isSelfA11yProtection = TamperResponsePolicy.isSelfA11yProtectionTamper(reason)
        )

        val auditSummary = reason.safeAuditSummary()
        if (response == TamperResponse.SILENT) {
            Log.i(TAG, "handleSecurityTamper SUPPRESSED during OEM security scan window ($auditSummary)")
            return
        }
        val nowRealtime = SystemClock.elapsedRealtime()
        onUpdateLastBlockTimestamp(nowRealtime)
        triggerBlockHaptic()
        Log.w(TAG, "SECURITY TAMPER INTERCEPTED: $auditSummary")

        showHudToast(toastMessage)

        if (response == TamperResponse.CONTEST_WITHOUT_NAVIGATING) {
            Log.w(TAG, "OEM scan window active: contested without global action ($auditSummary)")
            logTamper(scope, auditSummary)
            return
        }

        if (!PackageClassifier.isSettingsPackage(pkg.lowercase())) {
            sendGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        }

        val homeSent = sendGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        if (!homeSent) {
            Log.w(TAG, "HOME refused by navigation budget; dispatching fallback home intent.")
        }
        try {
            launchHomeIntent()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch home intent on security tamper", e)
        }

        val postedElapsed = SystemClock.elapsedRealtime()
        val postedUptime = SystemClock.uptimeMillis()
        postDelayed(Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS) {
            val elapsedDelta = SystemClock.elapsedRealtime() - postedElapsed
            val uptimeDelta = SystemClock.uptimeMillis() - postedUptime
            if (elapsedDelta > Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS + 250L) {
                Log.w(
                    TAG,
                    "MAIN_LOOPER_LAG tamper overlay delay=${elapsedDelta}ms " +
                        "(uptimeDelta=${uptimeDelta}ms, expected=${Timings.OVERLAY_MOUNT_AFTER_HOME_DELAY_MS}ms)"
                )
            }
            onTriggerBlockWithHomeAlreadySent(reason)
        }

        logTamper(scope, auditSummary)
    }

    private fun logTamper(scope: CoroutineScope, auditSummary: String) {
        scope.launch {
            repository.logEvent(EventType.APP_BLOCKED, "[SETTINGS_TAMPER] $auditSummary")
        }
    }

    companion object {
        private const val TAG = "FocusGuardService"
    }
}
