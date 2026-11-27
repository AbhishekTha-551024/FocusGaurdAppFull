package com.focusguard.app.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "UsageStatsReader"

/**
 * High-precision reader wrapping Android's UsageStatsManager.
 * Always scans `queryEvents(startOfToday, now)` (never `queryAndAggregateUsageStats` daily buckets,
 * which can bleed yesterday's usage into today on OEM/UTC bucket boundaries).
 */
@Singleton
class UsageStatsReader @Inject constructor(
    @ApplicationContext private val context: Context
) : ForegroundUsageSource {

    private val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    override fun getTodayForegroundMillis(packageName: String): Long {
        if (packageName.isBlank()) return 0L
        return scanTodayForegroundMillis(targetPackage = packageName.lowercase())[packageName.lowercase()] ?: 0L
    }

    fun getTodayForegroundMinutes(packageName: String): Int =
        (getTodayForegroundMillis(packageName) / 60_000L).toInt()

    fun getTodayForegroundMinutesBatch(): Map<String, Int> =
        scanTodayForegroundMillis().mapValues { (it.value / 60_000L).toInt() }

    override fun getAllTodayForegroundMillis(): Map<String, Long> =
        scanTodayForegroundMillis()

    @Suppress("DEPRECATION")
    private fun scanTodayForegroundMillis(targetPackage: String? = null): Map<String, Long> {
        if (!hasUsageAccessPermission() || usageStatsManager == null) {
            return emptyMap()
        }

        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val now = System.currentTimeMillis()
        if (now <= startOfToday) return emptyMap()

        return try {
            val events = usageStatsManager.queryEvents(startOfToday, now)
            val event = UsageEvents.Event()
            val totals = HashMap<String, Long>()
            val activeStarts = HashMap<String, Long>()
            val activeCounts = HashMap<String, Int>()

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val rawPkg = event.packageName ?: continue
                val pkg = rawPkg.lowercase()
                if (targetPackage != null && pkg != targetPackage) continue
                val ts = event.timeStamp.coerceIn(startOfToday, now)

                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED,
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        val prevCount = activeCounts[pkg] ?: 0
                        activeCounts[pkg] = prevCount + 1
                        if (prevCount == 0) {
                            activeStarts[pkg] = ts
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED,
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        val prevCount = activeCounts[pkg] ?: 0
                        if (prevCount <= 1) {
                            activeCounts.remove(pkg)
                            val start = activeStarts.remove(pkg)
                            if (start != null && ts >= start) {
                                totals[pkg] = (totals[pkg] ?: 0L) + (ts - start)
                            }
                        } else {
                            activeCounts[pkg] = prevCount - 1
                        }
                    }
                }
            }

            for ((pkg, start) in activeStarts) {
                if (now >= start) {
                    totals[pkg] = (totals[pkg] ?: 0L) + (now - start)
                }
            }
            totals
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query usage events", e)
            emptyMap()
        }
    }
}
