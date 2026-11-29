package com.focusguard.app.core.datastore

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.focusguard.app.domain.policy.BootTamperCheckInput
import com.focusguard.app.domain.policy.ServiceLivenessInput
import com.focusguard.app.domain.policy.TamperEvidencePolicy
import com.focusguard.app.domain.policy.TamperEvidenceReason
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

data class TamperAlertState(
    val reason: TamperEvidenceReason,
    val detectedAtWallMs: Long
)

@Singleton
class TamperEvidenceStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dePrefs by lazy { DirectBootStorage.deCache(context) }
    private val lastEventElapsedMs = AtomicLong(0L)

    private val _activeAlert = MutableStateFlow<TamperAlertState?>(readPersistedAlert())
    val activeAlert: StateFlow<TamperAlertState?> = _activeAlert.asStateFlow()

    fun recordEventHeartbeat(elapsedRealtimeMs: Long) {
        lastEventElapsedMs.set(elapsedRealtimeMs)
    }

    fun evaluateOnBootOrStart(protectionWanted: Boolean): TamperEvidenceReason {
        val currentBootCount = readBootCount()
        val lastBootCount = dePrefs.getInt(KEY_LAST_BOOT_COUNT, -1)
        val reason = TamperEvidencePolicy.evaluateBootDelta(
            BootTamperCheckInput(
                protectionWasWanted = protectionWanted,
                lastRecordedBootCount = lastBootCount,
                currentBootCount = currentBootCount
            )
        )
        if (currentBootCount >= 0 && currentBootCount != lastBootCount) {
            dePrefs.edit().putInt(KEY_LAST_BOOT_COUNT, currentBootCount).apply()
        }
        if (reason != TamperEvidenceReason.NONE) {
            persistAlert(reason, System.currentTimeMillis())
        }
        return reason
    }

    fun evaluateServiceLiveness(
        protectionWanted: Boolean,
        isEnabledInSettings: Boolean,
        isServiceBound: Boolean
    ): TamperEvidenceReason {
        val nowElapsed = SystemClock.elapsedRealtime()
        val reason = TamperEvidencePolicy.evaluateServiceLiveness(
            ServiceLivenessInput(
                protectionWanted = protectionWanted,
                isEnabledInSettings = isEnabledInSettings,
                isServiceBound = isServiceBound,
                elapsedSinceBootMs = nowElapsed,
                lastEventElapsedMs = lastEventElapsedMs.get(),
                nowElapsedMs = nowElapsed
            )
        )
        if (reason != TamperEvidenceReason.NONE && _activeAlert.value == null) {
            persistAlert(reason, System.currentTimeMillis())
        }
        return reason
    }

    fun dismissAlert() {
        dePrefs.edit()
            .remove(KEY_ALERT_REASON)
            .remove(KEY_ALERT_TIME_MS)
            .apply()
        _activeAlert.value = null
    }

    private fun persistAlert(reason: TamperEvidenceReason, wallMs: Long) {
        dePrefs.edit()
            .putString(KEY_ALERT_REASON, reason.name)
            .putLong(KEY_ALERT_TIME_MS, wallMs)
            .apply()
        _activeAlert.value = TamperAlertState(reason, wallMs)
    }

    private fun readPersistedAlert(): TamperAlertState? {
        val name = dePrefs.getString(KEY_ALERT_REASON, null) ?: return null
        val reason = runCatching { TamperEvidenceReason.valueOf(name) }.getOrNull() ?: return null
        if (reason == TamperEvidenceReason.NONE) return null
        val wallMs = dePrefs.getLong(KEY_ALERT_TIME_MS, 0L)
        return TamperAlertState(reason, wallMs)
    }

    private fun readBootCount(): Int = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: Exception) {
        -1
    }

    private companion object {
        const val KEY_LAST_BOOT_COUNT = "tamper_last_boot_count"
        const val KEY_ALERT_REASON = "tamper_alert_reason"
        const val KEY_ALERT_TIME_MS = "tamper_alert_time_ms"
    }
}
