package com.focusguard.app.usage

import com.focusguard.app.core.database.entity.AppTimeLimitEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeLimitEvaluatorTest {

    private class FakeClock(
        var wallMs: Long,
        var elapsedMs: Long,
        var dayKey: String
    ) : TimeLimitClock {
        override fun currentTimeMillis(): Long = wallMs
        override fun elapsedRealtimeMillis(): Long = elapsedMs
        override fun currentDayKey(): String = dayKey
    }

    private class FakeUsageSource(var fgMs: Long = 0L) : ForegroundUsageSource {
        override fun getTodayForegroundMillis(packageName: String): Long = fgMs
        override fun getAllTodayForegroundMillis(): Map<String, Long> =
            if (fgMs > 0L) mapOf("com.example.app" to fgMs) else emptyMap()
    }

    @Test
    fun `midnight rollover clears accumulated session usage and unblocks app`() {
        val statsReader = FakeUsageSource(0L)
        val clock = FakeClock(wallMs = 1_700_000_000_000L, elapsedMs = 10_000L, dayKey = "2026-11-27")
        val ledger = InMemoryTimeLimitUsageLedger()
        val evaluator = TimeLimitEvaluator(statsReader, clock, ledger)
        val limit = AppTimeLimitEntity(packageName = "com.example.app", appName = "App", dailyLimitMinutes = 2, isEnabled = true)

        evaluator.recordSessionUsage("com.example.app", 125_000L)
        assertTrue(evaluator.evaluate("com.example.app", limit) is LimitStatus.Exceeded)

        clock.wallMs += 3_600_000L
        clock.elapsedMs += 3_600_000L
        clock.dayKey = "2026-11-28"
        assertEquals(LimitStatus.Ok, evaluator.evaluate("com.example.app", limit))
    }

    @Test
    fun `persisted ledger survives process restart or reboot on same day`() {
        val statsReader = FakeUsageSource(0L)
        val clock = FakeClock(wallMs = 1_700_000_000_000L, elapsedMs = 10_000L, dayKey = "2026-11-27")
        val sharedLedger = InMemoryTimeLimitUsageLedger()
        val limit = AppTimeLimitEntity(packageName = "com.example.app", appName = "App", dailyLimitMinutes = 2, isEnabled = true)

        val firstInstance = TimeLimitEvaluator(statsReader, clock, sharedLedger)
        firstInstance.recordSessionUsage("com.example.app", 120_000L)

        val restartedInstance = TimeLimitEvaluator(statsReader, clock, sharedLedger)
        assertTrue(restartedInstance.evaluate("com.example.app", limit) is LimitStatus.Exceeded)
    }

    @Test
    fun `clock rollback tampering cannot reset todays exceeded limit`() {
        val statsReader = FakeUsageSource(0L)
        val clock = FakeClock(wallMs = 1_700_000_000_000L, elapsedMs = 10_000L, dayKey = "2026-11-27")
        val ledger = InMemoryTimeLimitUsageLedger()
        val evaluator = TimeLimitEvaluator(statsReader, clock, ledger)
        val limit = AppTimeLimitEntity(packageName = "com.example.app", appName = "App", dailyLimitMinutes = 2, isEnabled = true)

        evaluator.recordSessionUsage("com.example.app", 125_000L)
        assertTrue(evaluator.evaluate("com.example.app", limit) is LimitStatus.Exceeded)

        clock.wallMs -= 86_400_000L
        clock.elapsedMs += 5_000L
        clock.dayKey = "2026-11-26"
        assertTrue(evaluator.evaluate("com.example.app", limit) is LimitStatus.Exceeded)
    }

    @Test
    fun `does not double-count active session when statsMs already reflects foreground time`() {
        val statsReader = FakeUsageSource(90_000L)
        val clock = FakeClock(wallMs = 1_700_000_000_000L, elapsedMs = 10_000L, dayKey = "2026-11-27")
        val evaluator = TimeLimitEvaluator(statsReader, clock, InMemoryTimeLimitUsageLedger())

        assertEquals(90_000L, evaluator.getTodayUsageMillis("com.example.app", liveSessionMs = 90_000L))
    }

    @Test
    fun `direct boot locked init skips CE read and hydrates persisted ledger on unlock`() {
        val clock = FakeClock(wallMs = 1_700_000_000_000L, elapsedMs = 10_000L, dayKey = "2026-11-27")
        var readable = false
        val persisted = mutableMapOf("com.example.app" to 100_000L)
        val lockedAwareLedger = object : TimeLimitUsageLedger {
            override fun isStorageReadable(): Boolean = readable
            override fun readDayKey(): String? = if (readable) "2026-11-27" else null
            override fun readMaxWallMs(): Long = if (readable) 1_700_000_000_000L else 0L
            override fun readUsageMap(): Map<String, Long> = if (readable) persisted.toMap() else emptyMap()
            override fun writeSnapshot(dayKey: String, usage: Map<String, Long>, maxWallMs: Long) {
                if (!readable) return
                persisted.clear()
                persisted.putAll(usage)
            }
        }
        val evaluator = TimeLimitEvaluator(FakeUsageSource(0L), clock, lockedAwareLedger)
        evaluator.recordSessionUsage("com.example.app", 25_000L)

        readable = true
        evaluator.hydrateFromLedgerIfNeeded()

        assertEquals(125_000L, evaluator.getTodayUsageMillis("com.example.app"))
        assertEquals(125_000L, persisted["com.example.app"])
    }
}
