package com.focusguard.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.focusguard.app.core.database.entity.EventType
import com.focusguard.app.core.datastore.TamperEvidenceStore
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.policy.TamperEvidenceReason
import com.focusguard.app.utils.AccessibilityStatusChecker
import com.focusguard.app.worker.BatteryHealthScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "FGBootReceiver"

/**
 * Re-arms FocusGuard background checks, DPC policies, and pending changes
 * upon device boot, unlock, and package update.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    // Lazy on purpose: during LOCKED_BOOT_COMPLETED CE storage (Room/DataStore) is still locked.
    @Inject
    lateinit var repositoryProvider: dagger.Lazy<FocusGuardRepository>

    @Inject
    lateinit var tamperEvidenceStore: TamperEvidenceStore

    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Unhandled coroutine exception in BootReceiver", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + coroutineExceptionHandler)

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        Log.i(TAG, "Received broadcast action: $action")

        if (action == Intent.ACTION_LOCKED_BOOT_COMPLETED || AccessibilityStatusChecker.isDirectBootLocked(context)) {
            Log.i(TAG, "Direct Boot active ($action): deferring CE-backed startup until user unlock.")
            return
        }

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_USER_PRESENT ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        ) {
            val repository = repositoryProvider.get()

            // Re-enforce Device Owner policies if provisioned
            try {
                if (FocusGuardDeviceAdminReceiver.isDeviceOwner(context)) {
                    FocusGuardDeviceAdminReceiver.checkAndApplyUninstallBlocked(context)
                    FocusGuardDeviceAdminReceiver.enforceDpcSecurityPolicies(context)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to re-enforce DPC policies on boot: ${e.message}")
            }

            // Ensure periodic battery-optimization check is enqueued
            try {
                BatteryHealthScheduler.schedulePeriodicCheck(context)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to schedule battery health check: ${e.message}")
            }

            // Reconcile pending time-delay changes that matured while the device was off
            val pendingResult = goAsync()
            scope.launch {
                try {
                    repository.reconcilePendingChanges()
                    val tamperReason = tamperEvidenceStore.evaluateOnBootOrStart(
                        protectionWanted = repository.isFastUninstallProtectionEnabled()
                    )
                    if (tamperReason != TamperEvidenceReason.NONE) {
                        repository.logEvent(
                            type = EventType.SERVICE_ERROR,
                            detail = "Tamper evidence: ${tamperReason.name} at ${System.currentTimeMillis()}"
                        )
                    }
                    repository.logEvent(
                        type = EventType.ADMIN_ENABLED,
                        detail = "BootReceiver processed $action: policies verified and pending changes reconciled"
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Error reconciling pending changes on boot: ${e.message}", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
