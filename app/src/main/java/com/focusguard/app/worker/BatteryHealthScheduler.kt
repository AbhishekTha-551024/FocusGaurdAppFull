package com.focusguard.app.worker

import android.content.Context
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

private const val TAG = "BatteryHealthScheduler"

/**
 * Schedules the periodic [BatteryHealthWorker] check.
 */
object BatteryHealthScheduler {

    private const val UNIQUE_WORK_NAME = "focusguard_battery_health_check"

    fun schedulePeriodicCheck(context: Context): Boolean {
        val request = PeriodicWorkRequestBuilder<BatteryHealthWorker>(
            15, TimeUnit.MINUTES,
            5, TimeUnit.MINUTES
        ).build()

        return try {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
            Log.i(TAG, "Scheduled periodic BatteryHealthWorker")
            true
        } catch (e: IllegalStateException) {
            Log.w(TAG, "WorkManager not ready, battery health check skipped: ${e.message}")
            false
        }
    }
}
