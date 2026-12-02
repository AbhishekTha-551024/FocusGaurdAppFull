package com.focusguard.app.core.datastore

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import com.focusguard.app.core.common.constants.Timings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

private const val TAG = "FG:UptimeLedger"

/**
 * Monotonic device uptime ledger across reboots, resistant to wall-clock edits and NTP/1ms jitter.
 * Uses Settings.Global.BOOT_COUNT when available so same-boot reads track exact elapsedRealtime().
 */
@Singleton
class UptimeLedger @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val dePrefs: SharedPreferences by lazy { DirectBootStorage.deCache(context) }

    /** Accumulated monotonic uptime at [anchorRealtimeMs]. */
    private val totalMs = AtomicLong(NOT_HYDRATED)

    /** elapsedRealtime() paired with [totalMs]. */
    private val anchorRealtimeMs = AtomicLong(NO_ANCHOR)

    /** Legacy wall-clock boot identity fallback if BOOT_COUNT is unavailable. */
    private val anchorBootIdMs = AtomicLong(0L)

    /** OS monotonic boot counter paired with the anchor. */
    private val anchorBootCount = AtomicLong(NO_BOOT_COUNT)

    /** Ledger total when the timed lock was armed. */
    private val armedAtMs = AtomicLong(NOT_HYDRATED)

    private fun bootId(nowWallMs: Long, realtimeMs: Long): Long = nowWallMs - realtimeMs

    private fun readBootCount(): Long = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1).toLong()
    } catch (e: Exception) {
        Log.w(TAG, "BOOT_COUNT unavailable: ${e.message}")
        NO_BOOT_COUNT
    }

    private fun hydrate() {
        if (totalMs.get() != NOT_HYDRATED && armedAtMs.get() != NOT_HYDRATED) return
        try {
            val sp = dePrefs
            if (totalMs.get() == NOT_HYDRATED) {
                totalMs.set(sp.getLong(KEY_TOTAL_MS, 0L))
                anchorRealtimeMs.set(sp.getLong(KEY_ANCHOR_REALTIME_MS, NO_ANCHOR))
                anchorBootIdMs.set(sp.getLong(KEY_ANCHOR_BOOT_ID_MS, 0L))
                anchorBootCount.set(sp.getLong(KEY_ANCHOR_BOOT_COUNT, NO_BOOT_COUNT))
            }
            if (armedAtMs.get() == NOT_HYDRATED) {
                armedAtMs.set(sp.getLong(KEY_PROTECTION_ARMED_AT_MS, NO_ARM_STAMP))
            }
        } catch (e: Exception) {
            Log.w(TAG, "UptimeLedger hydrate failed: ${e.message}")
            if (totalMs.get() == NOT_HYDRATED) totalMs.set(0L)
            if (armedAtMs.get() == NOT_HYDRATED) armedAtMs.set(NO_ARM_STAMP)
        }
    }

    /** Monotonic uptime since boot, accumulated across reboots. Never rewinds. */
    fun currentUptimeMs(): Long = synchronized(this) {
        readOrCheckpoint(forcePersist = false)
    }

    /**
     * Returns [currentUptimeMs] and forces an immediate DE storage checkpoint so a newly queued
     * delay request cannot outrun its persisted anchor if the device reboots seconds later.
     */
    fun checkpointUptimeMs(): Long = synchronized(this) {
        readOrCheckpoint(forcePersist = true)
    }

    private fun readOrCheckpoint(forcePersist: Boolean): Long {
        hydrate()
        val realtime = SystemClock.elapsedRealtime().coerceAtLeast(0L)
        val boot = bootId(System.currentTimeMillis(), realtime)
        val currentBootCount = readBootCount()
        val storedTotal = totalMs.get()
        val storedAnchor = anchorRealtimeMs.get()
        val storedBoot = anchorBootIdMs.get()
        val storedBootCount = anchorBootCount.get()

        val result = computeAccrual(
            storedTotalMs = storedTotal,
            storedAnchorRealtimeMs = storedAnchor,
            storedBootIdMs = storedBoot,
            storedBootCount = storedBootCount,
            realtimeMs = realtime,
            bootIdMs = boot,
            currentBootCount = currentBootCount,
            forcePersist = forcePersist
        )

        if (result.shouldPersist) {
            totalMs.set(maxOf(result.totalMs, storedTotal))
            anchorRealtimeMs.set(realtime)
            anchorBootIdMs.set(boot)
            anchorBootCount.set(currentBootCount)
            persistLedger()
        }
        return result.totalMs
    }

    /** Called when a timed lock starts: pins the ledger value the countdown must run past. */
    fun recordProtectionArmedAt() {
        val total = synchronized(this) {
            currentUptimeMs().also { armedAtMs.set(it) }
        }
        persistArmedAt()
        Log.i(TAG, "UptimeLedger: timed lock armed at monotonic uptime ${total}ms")
    }

    /** Called when protection is dropped: there is no countdown left to prove. */
    fun clearProtectionArmedAt() {
        synchronized(this) { armedAtMs.set(NO_ARM_STAMP) }
        try {
            dePrefs.edit().remove(KEY_PROTECTION_ARMED_AT_MS).apply()
        } catch (e: Exception) {
            Log.w(TAG, "UptimeLedger clear failed: ${e.message}")
        }
    }

    /** Monotonic ms elapsed since the timed lock was armed (fails closed on missing stamp). */
    fun msSinceProtectionArmed(): Long {
        val total = currentUptimeMs()
        return synchronized(this) {
            val armedAt = armedAtMs.get()
            if (armedAt == NO_ARM_STAMP || armedAt < 0L || armedAt > total) {
                armedAtMs.set(total)
                persistArmedAt()
                0L
            } else {
                total - armedAt
            }
        }
    }

    private fun persistLedger() {
        try {
            dePrefs.edit()
                .putLong(KEY_TOTAL_MS, totalMs.get())
                .putLong(KEY_ANCHOR_REALTIME_MS, anchorRealtimeMs.get())
                .putLong(KEY_ANCHOR_BOOT_ID_MS, anchorBootIdMs.get())
                .putLong(KEY_ANCHOR_BOOT_COUNT, anchorBootCount.get())
                .apply()
        } catch (e: Exception) {
            Log.w(TAG, "UptimeLedger persist failed: ${e.message}")
        }
    }

    private fun persistArmedAt() {
        try {
            val armed = armedAtMs.get()
            val editor = dePrefs.edit()
            if (armed < 0L) editor.remove(KEY_PROTECTION_ARMED_AT_MS)
            else editor.putLong(KEY_PROTECTION_ARMED_AT_MS, armed)
            editor.apply()
        } catch (e: Exception) {
            Log.w(TAG, "UptimeLedger arm stamp persist failed: ${e.message}")
        }
    }

    internal data class AccrualResult(
        val totalMs: Long,
        val shouldPersist: Boolean
    )

    companion object {
        const val KEY_TOTAL_MS = "uptime_ledger_total_ms"
        const val KEY_ANCHOR_REALTIME_MS = "uptime_ledger_anchor_realtime_ms"
        const val KEY_ANCHOR_BOOT_ID_MS = "uptime_ledger_anchor_boot_id"
        const val KEY_ANCHOR_BOOT_COUNT = "uptime_ledger_anchor_boot_count"
        const val KEY_PROTECTION_ARMED_AT_MS = "protection_uptime_at_arm_ms"
        const val KEY_TIMED_LOCK_STILL_RUNNING = "protection_timed_lock_still_running"

        private const val NOT_HYDRATED = -1L
        private const val NO_ARM_STAMP = -2L
        private const val NO_ANCHOR = -3L
        internal const val NO_BOOT_COUNT = -1L
        private const val BOOT_ID_TOLERANCE_MS = 5_000L

        internal fun computeAccrual(
            storedTotalMs: Long,
            storedAnchorRealtimeMs: Long,
            storedBootIdMs: Long,
            storedBootCount: Long,
            realtimeMs: Long,
            bootIdMs: Long,
            currentBootCount: Long,
            forcePersist: Boolean
        ): AccrualResult {
            val safeRealtime = realtimeMs.coerceAtLeast(0L)
            if (storedAnchorRealtimeMs == NO_ANCHOR) {
                return AccrualResult(totalMs = storedTotalMs + safeRealtime, shouldPersist = true)
            }

            val sameBoot = when {
                currentBootCount > 0L && storedBootCount > 0L ->
                    currentBootCount == storedBootCount && safeRealtime >= storedAnchorRealtimeMs
                else ->
                    abs(bootIdMs - storedBootIdMs) <= BOOT_ID_TOLERANCE_MS &&
                        safeRealtime >= storedAnchorRealtimeMs
            }

            val accrued = if (sameBoot) {
                safeRealtime - storedAnchorRealtimeMs
            } else {
                Timings.UPTIME_LEDGER_MAX_STEP_MS.coerceAtMost(safeRealtime)
            }
            val needsBootCountUpgrade = currentBootCount > 0L && storedBootCount != currentBootCount
            val shouldPersist = forcePersist ||
                !sameBoot ||
                needsBootCountUpgrade ||
                accrued >= Timings.UPTIME_LEDGER_PERSIST_STEP_MS
            return AccrualResult(
                totalMs = storedTotalMs + accrued,
                shouldPersist = shouldPersist
            )
        }
    }
}
