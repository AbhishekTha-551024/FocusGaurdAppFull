package com.focusguard.app.usage

import com.focusguard.app.core.database.entity.AppTimeLimitEntity
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LimitStatus {
    object Ok : LimitStatus
    data class Warning(val remainingMinutes: Int, val usedMinutes: Int, val limitMinutes: Int) : LimitStatus
    data class Exceeded(val usedMinutes: Int, val limitMinutes: Int) : LimitStatus
}

internal fun trackingDateChanged(
    previousYear: Int,
    previousDayOfYear: Int,
    previousTimeZone: String,
    currentYear: Int,
    currentDayOfYear: Int,
    currentTimeZone: String
): Boolean = previousYear != currentYear ||
    previousDayOfYear != currentDayOfYear ||
    previousTimeZone != currentTimeZone

@Singleton
class TimeLimitEvaluator @Inject constructor(
    private val usageStatsReader: ForegroundUsageSource,
    private val clock: TimeLimitClock,
    private val ledger: TimeLimitUsageLedger
) {
    constructor(usageStatsReader: UsageStatsReader) : this(
        usageStatsReader = usageStatsReader,
        clock = SystemTimeLimitClock(),
        ledger = InMemoryTimeLimitUsageLedger()
    )

    private val accumulatedSessionMsToday = ConcurrentHashMap<String, Long>()
    private val trackingDayLock = Any()
    private var trackingDayKey: String
    private var maxObservedWallMs: Long
    private var hydratedFromLedger: Boolean = false

    init {
        val currentKey = clock.currentDayKey()
        val currentWall = clock.currentTimeMillis()
        if (ledger.isStorageReadable()) {
            hydratedFromLedger = true
            val savedDayKey = ledger.readDayKey()
            val savedMaxWall = ledger.readMaxWallMs()
            if (savedDayKey == currentKey || (savedDayKey != null && currentWall < savedMaxWall - CLOCK_ROLLBACK_TOLERANCE_MS)) {
                trackingDayKey = savedDayKey
                maxObservedWallMs = maxOf(savedMaxWall, currentWall)
                accumulatedSessionMsToday.putAll(ledger.readUsageMap())
            } else {
                trackingDayKey = currentKey
                maxObservedWallMs = currentWall
                ledger.writeSnapshot(currentKey, emptyMap(), maxObservedWallMs)
            }
        } else {
            trackingDayKey = currentKey
            maxObservedWallMs = currentWall
        }
    }

    /**
     * Hydrates persisted today usage once CE storage unlocks after a Direct Boot startup,
     * preserving any session milliseconds already recorded in RAM while locked.
     */
    fun hydrateFromLedgerIfNeeded() {
        val currentKey = clock.currentDayKey()
        val currentWall = clock.currentTimeMillis()
        synchronized(trackingDayLock) {
            if (hydratedFromLedger || !ledger.isStorageReadable()) return
            hydratedFromLedger = true
            val savedDayKey = ledger.readDayKey()
            val savedMaxWall = ledger.readMaxWallMs()
            if (savedDayKey == currentKey || (savedDayKey != null && currentWall < savedMaxWall - CLOCK_ROLLBACK_TOLERANCE_MS)) {
                trackingDayKey = savedDayKey
                maxObservedWallMs = maxOf(savedMaxWall, maxObservedWallMs, currentWall)
                for ((pkg, ms) in ledger.readUsageMap()) {
                    if (ms > 0L) accumulatedSessionMsToday.merge(pkg, ms, Long::plus)
                }
                if (accumulatedSessionMsToday.isNotEmpty()) {
                    ledger.writeSnapshot(trackingDayKey, accumulatedSessionMsToday, maxObservedWallMs)
                }
            } else {
                ledger.writeSnapshot(trackingDayKey, accumulatedSessionMsToday, maxObservedWallMs)
            }
        }
    }

    fun currentDayKey(): String {
        checkDayReset()
        return trackingDayKey
    }

    private fun checkDayReset() {
        val currentKey = clock.currentDayKey()
        val currentWall = clock.currentTimeMillis()
        synchronized(trackingDayLock) {
            val isClockRolledBack = currentWall < maxObservedWallMs - CLOCK_ROLLBACK_TOLERANCE_MS
            if (!isClockRolledBack && currentKey != trackingDayKey) {
                accumulatedSessionMsToday.clear()
                trackingDayKey = currentKey
                maxObservedWallMs = currentWall
                ledger.writeSnapshot(trackingDayKey, emptyMap(), maxObservedWallMs)
            } else if (currentWall > maxObservedWallMs) {
                maxObservedWallMs = currentWall
            }
        }
    }

    fun recordSessionUsage(packageName: String, elapsedMs: Long) {
        if (elapsedMs <= 0L) return
        checkDayReset()
        val pkg = packageName.lowercase()
        accumulatedSessionMsToday.merge(pkg, elapsedMs, Long::plus)
        synchronized(trackingDayLock) {
            ledger.writeSnapshot(trackingDayKey, accumulatedSessionMsToday, maxObservedWallMs)
        }
    }

    fun getTodayUsageMillis(packageName: String, liveSessionMs: Long = 0L): Long {
        checkDayReset()
        val pkg = packageName.lowercase()
        val statsMs = usageStatsReader.getTodayForegroundMillis(pkg)
        val accumulatedMs = accumulatedSessionMsToday[pkg] ?: 0L
        // statsMs already includes the live session when UsageStatsManager is up to date,
        // so take maxOf(statsMs, accumulatedMs + liveSessionMs) to avoid double-counting.
        return maxOf(statsMs, accumulatedMs + liveSessionMs.coerceAtLeast(0L))
    }

    fun getTodayForegroundMinutes(packageName: String, liveSessionMs: Long = 0L): Int =
        (getTodayUsageMillis(packageName, liveSessionMs) / 60_000L).toInt()

    fun evaluate(packageName: String, limitEntity: AppTimeLimitEntity, liveSessionMs: Long = 0L): LimitStatus {
        if (!limitEntity.isEnabled || limitEntity.dailyLimitMinutes <= 0) {
            return LimitStatus.Ok
        }

        val totalUsedMs = getTodayUsageMillis(packageName, liveSessionMs)
        val limitMs = limitEntity.dailyLimitMinutes * 60_000L
        val limitMinutes = limitEntity.dailyLimitMinutes
        val usedMinutes = (totalUsedMs / 60_000L).toInt()

        return when {
            totalUsedMs >= limitMs -> LimitStatus.Exceeded(
                usedMinutes = maxOf(usedMinutes, limitMinutes),
                limitMinutes = limitMinutes
            )
            totalUsedMs >= (limitMs - 5 * 60_000L).coerceAtLeast(60_000L) -> {
                val remainingMinutes = ((limitMs - totalUsedMs) / 60_000L).toInt().coerceAtLeast(0)
                LimitStatus.Warning(
                    remainingMinutes = remainingMinutes,
                    usedMinutes = usedMinutes,
                    limitMinutes = limitMinutes
                )
            }
            else -> LimitStatus.Ok
        }
    }

    fun getRemainingMillis(packageName: String, limitEntity: AppTimeLimitEntity, liveSessionMs: Long = 0L): Long {
        if (!limitEntity.isEnabled) return Long.MAX_VALUE
        val totalUsedMs = getTodayUsageMillis(packageName, liveSessionMs)
        val limitMs = limitEntity.dailyLimitMinutes * 60_000L
        return (limitMs - totalUsedMs).coerceAtLeast(0L)
    }

    fun getExceededPackages(limits: Collection<AppTimeLimitEntity>): Set<String> {
        checkDayReset()
        val usageMap = usageStatsReader.getAllTodayForegroundMillis()
        val exceeded = mutableSetOf<String>()

        for (limit in limits) {
            if (!limit.isEnabled) continue
            val pkg = limit.packageName.lowercase()
            val statsMs = usageMap[pkg] ?: 0L
            val accumMs = accumulatedSessionMsToday[pkg] ?: 0L
            val totalMs = maxOf(statsMs, accumMs)
            val limitMs = limit.dailyLimitMinutes * 60_000L
            if (totalMs >= limitMs) {
                exceeded.add(pkg)
            }
        }
        return exceeded
    }

    private companion object {
        const val CLOCK_ROLLBACK_TOLERANCE_MS = 60_000L
    }
}
