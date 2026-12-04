package com.focusguard.app

import android.app.Application
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.focusguard.app.core.datastore.DirectBootStorage
import com.focusguard.app.core.designsystem.theme.ThemeModeSync
import com.focusguard.app.domain.model.ThemeMode
import com.focusguard.app.observer.AccessibilityStateObserver
import com.focusguard.app.service.utils.FgDiagnostics
import com.focusguard.app.utils.AccessibilityStatusChecker
import com.focusguard.app.worker.BatteryHealthScheduler
import com.focusguard.app.worker.UsagePollingWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

private const val WORKER_SCHEDULING_RETRY_MS = 3_000L
private const val MAX_WORKER_SCHEDULING_ATTEMPTS = 10

/**
 * FocusGuardApplication
 * ====================
 * App entry point — initializes Hilt DI, schedules periodic background workers,
 * and starts CloudSyncEngine for offline-first bidirectional synchronization.
 */
@HiltAndroidApp
class FocusGuardApplication : Application(), Configuration.Provider {
    private val maintenanceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    // Lazy on purpose: constructing CloudSyncEngine pulls in FirebaseAuth, whose own preferences
    // live in CE storage. Eager field injection would therefore crash every process the framework
    // starts before first user unlock.
    @Inject
    lateinit var cloudSyncEngine: dagger.Lazy<com.focusguard.app.sync.CloudSyncEngine>

    @Inject
    lateinit var repository: dagger.Lazy<com.focusguard.app.data.repository.FocusGuardRepository>

    // Lazy for the same Direct Boot reason: the restore engine reaches Firestore, hence FirebaseAuth.
    @Inject
    lateinit var commitmentRestoreEngine: dagger.Lazy<com.focusguard.app.commitment.CommitmentRestoreEngine>

    @Inject
    lateinit var ceStorageGate: dagger.Lazy<com.focusguard.app.core.startup.CeStorageGate>

    @Inject
    lateinit var billingRepository: dagger.Lazy<com.focusguard.app.feature.subscription.data.BillingRepository>

    /** Process-level Settings toggle detector (outlives the AccessibilityService). */
    private var accessibilityObserver: AccessibilityStateObserver? = null
    private val unlockedStartupRan = java.util.concurrent.atomic.AtomicBoolean(false)

    private fun runPostUnlockStartup() {
        if (!unlockedStartupRan.compareAndSet(false, true)) return
        billingRepository.get().configureIfReady()
        startCommitmentRestore()
        cloudSyncEngine.get().startSync()
        registerProcessLevelAccessibilityObserver()
        startBackgroundMaintenance()
    }

    override fun onCreate() {
        // Primary User (Owner) Verification: FocusGuard must not run inside cloned/dual spaces.
        val userId = Process.myUid() / 100000
        if (userId != 0) {
            Log.e("FocusGuardApp", "FATAL: FocusGuard cannot run inside cloned/dual space (UserId: $userId). Terminating.")
            kotlin.system.exitProcess(1)
        }

        super.onCreate()

        val isDirectBoot = AccessibilityStatusChecker.isDirectBootLocked(this)
        if (BuildConfig.DEBUG) {
            Log.i("FG:Boot", "Application.onCreate t=${SystemClock.elapsedRealtime()} directBoot=$isDirectBoot")
        }

        applyNightModeOverride(ThemeModeSync.readSync(this))

        FgDiagnostics.logHistoricalExitReasons(this)

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("FocusGuardApp", "FATAL UNCAUGHT EXCEPTION on thread ${thread.name}: ${throwable.message}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }

        if (!isDirectBoot) {
            runPostUnlockStartup()
        } else {
            Log.i("FocusGuardApp", "Direct Boot mode active: deferring CloudSync and WorkManager until device unlock.")
            val unlockReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action == Intent.ACTION_USER_UNLOCKED) {
                        if (BuildConfig.DEBUG) {
                            Log.i("FG:Boot", "ACTION_USER_UNLOCKED source=app t=${SystemClock.elapsedRealtime()}")
                        }
                        ceStorageGate.get().notifyUnlocked()
                        try {
                            unregisterReceiver(this)
                        } catch (e: Exception) {
                            Log.d("FocusGuardApp", "unregisterReceiver error: ${e.message}")
                        }
                        Log.i("FocusGuardApp", "Device unlocked (ACTION_USER_UNLOCKED): starting CloudSync and WorkManager.")
                        runPostUnlockStartup()
                    }
                }
            }
            try {
                registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_UNLOCKED))
                if (!AccessibilityStatusChecker.isDirectBootLocked(this)) {
                    ceStorageGate.get().notifyUnlocked()
                    try {
                        unregisterReceiver(unlockReceiver)
                    } catch (e: Exception) {
                        Log.d("FocusGuardApp", "unregisterReceiver post-check error: ${e.message}")
                    }
                    runPostUnlockStartup()
                }
            } catch (e: Exception) {
                Log.e("FocusGuardApp", "Failed to register USER_UNLOCKED receiver: ${e.message}")
            }
        }
    }

    /**
     * Cancels persisted WorkManager jobs, notifications, notification channels, and DE cache keys
     * left behind by earlier app versions so updated installs stay clean.
     */
    private fun startBackgroundMaintenance() {
        maintenanceScope.launch {
            cleanupRetiredWorkersAndChannels()
            scheduleBackgroundWorkers()
        }
    }

    private fun cleanupRetiredWorkersAndChannels() {
        try {
            val wm = WorkManager.getInstance(this)
            wm.cancelUniqueWork("focusguard_accessibility_health_watchdog")
            wm.cancelUniqueWork("focusguard_accessibility_heal_check")
        } catch (e: Exception) {
            Log.d("FocusGuardApp", "Retired work cleanup skipped: ${e.message}")
        }

        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(9905)
            nm?.cancel(9906)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm?.deleteNotificationChannel("focusguard_boot_shield_channel")
                nm?.deleteNotificationChannel("focusguard_health_channel")
            }
        } catch (e: Exception) {
            Log.d("FocusGuardApp", "Retired channel cleanup skipped: ${e.message}")
        }

        try {
            DirectBootStorage.deCache(this).edit()
                .remove("a11y_enabled_services_mirror")
                .remove("uninstall_teardown_requested_elapsed")
                .remove("uninstall_teardown_protection_enabled")
                .remove("uninstall_teardown_days")
                .remove("uninstall_teardown_expiry")
                .apply()
        } catch (e: Exception) {
            Log.d("FocusGuardApp", "Retired DE cache cleanup skipped: ${e.message}")
        }
    }

    private fun registerProcessLevelAccessibilityObserver() {
        if (accessibilityObserver != null) return
        try {
            accessibilityObserver = AccessibilityStateObserver(
                context = this,
                repository = repository.get(),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            ).also { it.register() }
            Log.i("FocusGuardApp", "Process-level Accessibility ContentObserver registered successfully.")
        } catch (e: Exception) {
            Log.e("FocusGuardApp", "Failed to register process-level ContentObserver: ${e.message}")
        }
    }

    private fun startCommitmentRestore() {
        try {
            commitmentRestoreEngine.get().start()
        } catch (e: Exception) {
            Log.e("FocusGuardApp", "Commitment restore could not start: ${e.javaClass.simpleName}")
        }
    }

    private fun scheduleBackgroundWorkers(attempt: Int = 0) {
        try {
            val batteryScheduled = BatteryHealthScheduler.schedulePeriodicCheck(this)

            val usageAuditRequest = PeriodicWorkRequestBuilder<UsagePollingWorker>(
                15, TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "focusguard_usage_audit",
                ExistingPeriodicWorkPolicy.KEEP,
                usageAuditRequest
            )

            if (!batteryScheduled) scheduleBatteryHealthRetry()
        } catch (e: IllegalStateException) {
            Log.w(
                "FocusGuardApp",
                "WorkManager not initialised yet (attempt ${attempt + 1}): ${e.message}"
            )
            if (attempt < MAX_WORKER_SCHEDULING_ATTEMPTS) {
                maintenanceScope.launch {
                    delay(WORKER_SCHEDULING_RETRY_MS)
                    scheduleBackgroundWorkers(attempt + 1)
                }
            }
        } catch (e: Exception) {
            Log.e("FocusGuardApp", "Failed to schedule WorkManager workers: ${e.message}", e)
        }
    }

    private fun scheduleBatteryHealthRetry() {
        maintenanceScope.launch {
            delay(WORKER_SCHEDULING_RETRY_MS)
            BatteryHealthScheduler.schedulePeriodicCheck(this@FocusGuardApplication)
        }
    }

    companion object {
        fun applyNightModeOverride(mode: ThemeMode) {
            val nightMode = when (mode) {
                ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
            }
            AppCompatDelegate.setDefaultNightMode(nightMode)
        }
    }
}
