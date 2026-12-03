package com.focusguard.app.core.datastore

import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import androidx.datastore.preferences.core.edit
import com.focusguard.app.domain.model.DeepFocusClockSample
import com.focusguard.app.domain.model.DeepFocusEvaluation
import com.focusguard.app.domain.model.DeepFocusLedgerSnapshot
import com.focusguard.app.domain.model.DeepFocusPhase
import com.focusguard.app.domain.model.DeepFocusStateMachine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionPreferences @Inject constructor(
    private val core: PreferencesCore
) {
    private val dataStore = core.dataStore
    private val syncPrefs get() = core.syncPrefs
    private val dePrefs get() = DirectBootStorage.deCache(core.context)
    private val prefScope = core.prefScope

    fun readClockSample(): DeepFocusClockSample {
        val bootCount = try {
            Settings.Global.getInt(core.context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        } catch (_: Throwable) {
            -1
        }
        return DeepFocusClockSample(
            wallMs = System.currentTimeMillis(),
            elapsedRealtimeMs = SystemClock.elapsedRealtime(),
            bootCount = bootCount
        )
    }

    fun readMonotonicSessionEvaluation(): DeepFocusEvaluation {
        val primary = if (syncPrefs.getBoolean(KEY_ACTIVE, false)) syncPrefs else dePrefs
        val isActive = primary.getBoolean(KEY_ACTIVE, false)
        if (!isActive) {
            return DeepFocusStateMachine.evaluate(DeepFocusLedgerSnapshot(), readClockSample())
        }
        val now = readClockSample()
        val endWall = primary.getLong(KEY_END_WALL_MS, 0L)
        val totalMins = primary.getInt(KEY_TOTAL_MINUTES, 25).coerceAtLeast(1)
        val durationMs = primary.getLong(KEY_DURATION_MS, 0L)
        val snapshot = if (durationMs > 0L) {
            DeepFocusLedgerSnapshot(
                isActive = true,
                startWallMs = primary.getLong(KEY_START_WALL_MS, now.wallMs),
                endWallMs = endWall,
                startElapsedMs = primary.getLong(KEY_START_ELAPSED_MS, now.elapsedRealtimeMs),
                durationMs = durationMs,
                accruedMs = primary.getLong(KEY_ACCRUED_MS, 0L),
                anchorElapsedMs = primary.getLong(KEY_ANCHOR_ELAPSED_MS, now.elapsedRealtimeMs),
                anchorBootIdMs = primary.getLong(KEY_ANCHOR_BOOT_ID_MS, now.wallMs - now.elapsedRealtimeMs),
                anchorBootCount = primary.getInt(KEY_ANCHOR_BOOT_COUNT, now.bootCount),
                totalMinutes = totalMins
            )
        } else {
            // Backward compatibility for sessions started without monotonic ledger keys.
            val fallbackRemaining = (endWall - now.wallMs).coerceAtLeast(0L)
            val fallbackDuration = (totalMins * 60_000L).coerceAtLeast(fallbackRemaining)
            val fallbackAccrued = (fallbackDuration - fallbackRemaining).coerceAtLeast(0L)
            DeepFocusLedgerSnapshot(
                isActive = fallbackRemaining > 0L,
                startWallMs = endWall - fallbackDuration,
                endWallMs = endWall,
                startElapsedMs = now.elapsedRealtimeMs,
                durationMs = fallbackDuration,
                accruedMs = fallbackAccrued,
                anchorElapsedMs = now.elapsedRealtimeMs,
                anchorBootIdMs = now.wallMs - now.elapsedRealtimeMs,
                anchorBootCount = now.bootCount,
                totalMinutes = totalMins
            )
        }

        val evaluation = DeepFocusStateMachine.evaluate(snapshot, now)
        if (evaluation.phase == DeepFocusPhase.EXPIRED) {
            writeActiveLockState(false, evaluation.updatedSnapshot, null)
        } else if (evaluation.didReanchor || durationMs <= 0L) {
            writeActiveLockState(true, evaluation.updatedSnapshot, null)
        }
        return evaluation
    }

    val syncSessionLockActive: Boolean
        get() {
            val phase = readMonotonicSessionEvaluation().phase
            return phase == DeepFocusPhase.ACTIVE || phase == DeepFocusPhase.PAUSED_ALLOWLIST
        }

    val syncSessionEndTimeMs: Long
        get() = readPrefsLong(KEY_END_WALL_MS, 0L)

    val syncSessionTotalMinutes: Int
        get() = readPrefsInt(KEY_TOTAL_MINUTES, 25)

    val syncSuitcasePackages: Set<String>
        get() = (syncPrefs.getStringSet(KEY_SUITCASE, null)
            ?: dePrefs.getStringSet(KEY_SUITCASE, null)
            ?: emptySet())

    val syncActiveSessionSuitcasePackages: Set<String>
        get() = (syncPrefs.getStringSet(KEY_ACTIVE_SESSION_SUITCASE, null)
            ?: dePrefs.getStringSet(KEY_ACTIVE_SESSION_SUITCASE, null)
            ?: syncSuitcasePackages)

    val syncEmergencyParachutesCount: Int
        get() {
            replenishDailyParachuteIfNeeded()
            return syncPrefs.getInt("emergency_parachutes_count", 2)
        }

    val syncTotalFocusSessionsCompleted: Int
        get() = syncPrefs.getInt("total_focus_sessions_completed", 0)

    val syncTotalFocusMinutesCompleted: Long
        get() = syncPrefs.getLong("total_focus_minutes_completed", 0L)

    fun replenishDailyParachuteIfNeeded() {
        val today = core.getTodayDateString()
        val lastDate = syncPrefs.getString("last_parachute_regen_date", "")
        if (today != lastDate) {
            val current = syncPrefs.getInt("emergency_parachutes_count", 2)
            if (current < 2) {
                val updated = (current + 1).coerceAtMost(2)
                syncPrefs.edit()
                    .putInt("emergency_parachutes_count", updated)
                    .putString("last_parachute_regen_date", today)
                    .apply()
                prefScope.launch {
                    try {
                        dataStore.edit {
                            it[PreferenceKeys.EMERGENCY_PARACHUTES_COUNT] = updated
                            it[PreferenceKeys.LAST_PARACHUTE_REGEN_DATE] = today
                        }
                    } catch (e: Exception) {
                        android.util.Log.d("SessionPrefs", "Failed to update parachute count: ${e.message}")
                    }
                }
            } else {
                syncPrefs.edit().putString("last_parachute_regen_date", today).apply()
            }
        }
    }

    fun startSessionLockSync(snapshot: DeepFocusLedgerSnapshot, suitcasePackages: Set<String>) {
        writeActiveLockState(true, snapshot, suitcasePackages)
    }

    fun clearSessionLockSync() {
        writeInactiveLockState()
    }

    suspend fun startSessionLock(durationMinutes: Int, suitcasePackages: Set<String>) {
        val currentEval = readMonotonicSessionEvaluation()
        val snapshot = if (currentEval.updatedSnapshot.isActive && currentEval.updatedSnapshot.durationMs > 0L) {
            currentEval.updatedSnapshot
        } else {
            DeepFocusStateMachine.start(durationMinutes, readClockSample())
        }
        writeActiveLockState(true, snapshot, suitcasePackages)

        dataStore.edit {
            it[PreferenceKeys.SESSION_LOCK_ACTIVE] = true
            it[PreferenceKeys.SESSION_END_TIME_MS] = snapshot.endWallMs
            it[PreferenceKeys.SESSION_TOTAL_MINUTES] = snapshot.totalMinutes
            it[PreferenceKeys.SESSION_SUITCASE_PACKAGES] = suitcasePackages
        }
    }

    suspend fun stopSessionLock() {
        writeInactiveLockState()
        dataStore.edit { it[PreferenceKeys.SESSION_LOCK_ACTIVE] = false }
    }

    suspend fun consumeEmergencyParachute(): Boolean {
        val current = syncPrefs.getInt("emergency_parachutes_count", 2)
        if (current <= 0) return false
        val updated = current - 1
        syncPrefs.edit().putInt("emergency_parachutes_count", updated).apply()
        writeInactiveLockState()
        dataStore.edit {
            it[PreferenceKeys.EMERGENCY_PARACHUTES_COUNT] = updated
            it[PreferenceKeys.SESSION_LOCK_ACTIVE] = false
        }
        return true
    }

    val suitcasePackages: Flow<Set<String>> = core.unlockedData.map {
        it[PreferenceKeys.SESSION_SUITCASE_PACKAGES] ?: emptySet()
    }
    val totalFocusSessionsCompleted: Flow<Int> = core.unlockedData.map {
        it[PreferenceKeys.TOTAL_FOCUS_SESSIONS_COMPLETED] ?: 0
    }
    val totalFocusMinutesCompleted: Flow<Long> = core.unlockedData.map {
        it[PreferenceKeys.TOTAL_FOCUS_MINUTES_COMPLETED] ?: 0L
    }

    suspend fun saveSuitcasePackages(packages: Set<String>) {
        syncPrefs.edit().putStringSet(KEY_SUITCASE, packages).apply()
        runCatching { dePrefs.edit().putStringSet(KEY_SUITCASE, packages).apply() }
        dataStore.edit { it[PreferenceKeys.SESSION_SUITCASE_PACKAGES] = packages }
    }

    suspend fun restoreLifetimeStats(sessions: Int, minutes: Long) {
        val safeSessions = sessions.coerceAtLeast(0)
        val safeMinutes = minutes.coerceAtLeast(0L)
        syncPrefs.edit()
            .putInt("total_focus_sessions_completed", safeSessions)
            .putLong("total_focus_minutes_completed", safeMinutes)
            .apply()
        dataStore.edit {
            it[PreferenceKeys.TOTAL_FOCUS_SESSIONS_COMPLETED] = safeSessions
            it[PreferenceKeys.TOTAL_FOCUS_MINUTES_COMPLETED] = safeMinutes
        }
    }

    suspend fun recordCompletedSession(durationMinutes: Int) {
        val sessions = syncPrefs.getInt("total_focus_sessions_completed", 0) + 1
        val minutes = syncPrefs.getLong("total_focus_minutes_completed", 0L) + durationMinutes
        val parachutes = (syncPrefs.getInt("emergency_parachutes_count", 2) + 1).coerceAtMost(2)
        syncPrefs.edit()
            .putInt("total_focus_sessions_completed", sessions)
            .putLong("total_focus_minutes_completed", minutes)
            .putInt("emergency_parachutes_count", parachutes)
            .apply()
        writeInactiveLockState()
        dataStore.edit {
            it[PreferenceKeys.SESSION_LOCK_ACTIVE] = false
            it[PreferenceKeys.TOTAL_FOCUS_SESSIONS_COMPLETED] = sessions
            it[PreferenceKeys.TOTAL_FOCUS_MINUTES_COMPLETED] = minutes
            it[PreferenceKeys.EMERGENCY_PARACHUTES_COUNT] = parachutes
        }
    }

    private fun readPrefsLong(key: String, defaultVal: Long): Long =
        if (syncPrefs.contains(key)) syncPrefs.getLong(key, defaultVal) else dePrefs.getLong(key, defaultVal)

    private fun readPrefsInt(key: String, defaultVal: Int): Int =
        if (syncPrefs.contains(key)) syncPrefs.getInt(key, defaultVal) else dePrefs.getInt(key, defaultVal)

    private fun writeActiveLockState(
        active: Boolean,
        snapshot: DeepFocusLedgerSnapshot,
        suitcasePackages: Set<String>?
    ) {
        fun SharedPreferences.Editor.populate(): SharedPreferences.Editor = apply {
            putBoolean(KEY_ACTIVE, active)
            putLong(KEY_START_WALL_MS, snapshot.startWallMs)
            putLong(KEY_END_WALL_MS, snapshot.endWallMs)
            putLong(KEY_START_ELAPSED_MS, snapshot.startElapsedMs)
            putLong(KEY_DURATION_MS, snapshot.durationMs)
            putLong(KEY_ACCRUED_MS, snapshot.accruedMs)
            putLong(KEY_ANCHOR_ELAPSED_MS, snapshot.anchorElapsedMs)
            putLong(KEY_ANCHOR_BOOT_ID_MS, snapshot.anchorBootIdMs)
            putInt(KEY_ANCHOR_BOOT_COUNT, snapshot.anchorBootCount)
            putInt(KEY_TOTAL_MINUTES, snapshot.totalMinutes)
            if (suitcasePackages != null) {
                putStringSet(KEY_ACTIVE_SESSION_SUITCASE, suitcasePackages)
                putStringSet(KEY_SUITCASE, suitcasePackages)
            }
        }
        runCatching { syncPrefs.edit().populate().apply() }
        runCatching { dePrefs.edit().populate().apply() }
    }

    private fun writeInactiveLockState() {
        fun SharedPreferences.Editor.clearLock(): SharedPreferences.Editor = apply {
            putBoolean(KEY_ACTIVE, false)
            putLong(KEY_DURATION_MS, 0L)
            putLong(KEY_ACCRUED_MS, 0L)
            remove(KEY_ACTIVE_SESSION_SUITCASE)
        }
        runCatching { syncPrefs.edit().clearLock().apply() }
        runCatching { dePrefs.edit().clearLock().apply() }
    }

    private companion object {
        const val KEY_ACTIVE = "session_lock_active"
        const val KEY_START_WALL_MS = "session_start_wall_ms"
        const val KEY_END_WALL_MS = "session_end_time_ms"
        const val KEY_START_ELAPSED_MS = "session_start_elapsed_ms"
        const val KEY_DURATION_MS = "session_duration_ms"
        const val KEY_ACCRUED_MS = "session_accrued_ms"
        const val KEY_ANCHOR_ELAPSED_MS = "session_anchor_elapsed_ms"
        const val KEY_ANCHOR_BOOT_ID_MS = "session_anchor_boot_id_ms"
        const val KEY_ANCHOR_BOOT_COUNT = "session_anchor_boot_count"
        const val KEY_TOTAL_MINUTES = "session_total_minutes"
        const val KEY_SUITCASE = "session_suitcase_packages"
        const val KEY_ACTIVE_SESSION_SUITCASE = "session_active_suitcase_packages"
    }
}

