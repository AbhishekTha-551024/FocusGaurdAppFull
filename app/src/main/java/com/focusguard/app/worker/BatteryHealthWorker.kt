package com.focusguard.app.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.focusguard.app.R
import com.focusguard.app.core.common.constants.NotificationIds
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.receiver.FocusGuardDeviceAdminReceiver
import com.focusguard.app.ui.onboarding.OnboardingActivity
import com.focusguard.app.utils.BatteryOptimizationHelper
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

private const val TAG = "BatteryHealthWorker"
private const val CHANNEL_ID = "focusguard_battery_health_channel"

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BatteryHealthWorkerEntryPoint {
    fun repository(): FocusGuardRepository
}

/**
 * Periodic worker that verifies battery optimization exemption remains granted while protection is active.
 */
class BatteryHealthWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val repository: FocusGuardRepository by lazy {
        EntryPointAccessors.fromApplication(
            appContext,
            BatteryHealthWorkerEntryPoint::class.java
        ).repository()
    }

    override suspend fun doWork(): Result {
        return try {
            val isProtectionActive =
                repository.isFastUninstallProtectionEnabled() &&
                    FocusGuardDeviceAdminReceiver.isDeviceAdminActive(appContext)
            val isBatteryExempt = BatteryOptimizationHelper.isBatteryOptimizationIgnored(appContext)
            if (isProtectionActive && !isBatteryExempt) {
                Log.w(TAG, "Battery optimization exemption was revoked while protection is active.")
                postBatteryOptimizationNotification()
            }
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error checking battery optimization status: ${e.message}", e)
            Result.success()
        }
    }

    private fun postBatteryOptimizationNotification() {
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "FocusGuard Battery Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when battery optimization may pause background protection"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(appContext, OnboardingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setContentTitle("FocusGuard Battery Optimization Warning")
            .setContentText("Battery exemption was revoked. Background protection may be paused by OS.")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        notificationManager.notify(NotificationIds.ID_BATTERY_OPTIMIZATION_ALERT, notification)
    }
}
