package com.focusguard.app.usage

import android.content.Context
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

interface ForegroundUsageSource {
    fun getTodayForegroundMillis(packageName: String): Long
    fun getAllTodayForegroundMillis(): Map<String, Long>
}

interface TimeLimitClock {
    fun currentTimeMillis(): Long
    fun elapsedRealtimeMillis(): Long
    fun currentDayKey(): String
}

@Singleton
class SystemTimeLimitClock @Inject constructor() : TimeLimitClock {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
    override fun currentDayKey(): String =
        Instant.ofEpochMilli(currentTimeMillis())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
}

interface TimeLimitUsageLedger {
    fun readDayKey(): String?
    fun readUsageMap(): Map<String, Long>
    fun readMaxWallMs(): Long
    fun writeSnapshot(dayKey: String, usage: Map<String, Long>, maxWallMs: Long)
}

class InMemoryTimeLimitUsageLedger : TimeLimitUsageLedger {
    private var dayKey: String? = null
    private var maxWallMs: Long = 0L
    private val map = ConcurrentHashMap<String, Long>()

    override fun readDayKey(): String? = dayKey
    override fun readUsageMap(): Map<String, Long> = map.toMap()
    override fun readMaxWallMs(): Long = maxWallMs
    override fun writeSnapshot(dayKey: String, usage: Map<String, Long>, maxWallMs: Long) {
        this.dayKey = dayKey
        this.maxWallMs = maxWallMs
        map.clear()
        map.putAll(usage)
    }
}

@Singleton
class PrefsTimeLimitUsageLedger @Inject constructor(
    @ApplicationContext context: Context
) : TimeLimitUsageLedger {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun readDayKey(): String? = prefs.getString(KEY_DAY, null)

    override fun readMaxWallMs(): Long = prefs.getLong(KEY_MAX_WALL_MS, 0L)

    override fun readUsageMap(): Map<String, Long> {
        val raw = prefs.getStringSet(KEY_USAGE_ENTRIES, emptySet()).orEmpty()
        val result = HashMap<String, Long>(raw.size)
        for (entry in raw) {
            val sep = entry.indexOf('=')
            if (sep > 0) {
                val pkg = entry.substring(0, sep)
                val ms = entry.substring(sep + 1).toLongOrNull() ?: 0L
                if (ms > 0L) result[pkg] = ms
            }
        }
        return result
    }

    override fun writeSnapshot(dayKey: String, usage: Map<String, Long>, maxWallMs: Long) {
        val encoded = usage.entries
            .filter { it.value > 0L }
            .map { "${it.key}=${it.value}" }
            .toSet()
        prefs.edit()
            .putString(KEY_DAY, dayKey)
            .putLong(KEY_MAX_WALL_MS, maxWallMs)
            .putStringSet(KEY_USAGE_ENTRIES, encoded)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "focusguard_time_limit_ledger"
        const val KEY_DAY = "ledger_day_key"
        const val KEY_MAX_WALL_MS = "ledger_max_wall_ms"
        const val KEY_USAGE_ENTRIES = "ledger_usage_entries"
    }
}
