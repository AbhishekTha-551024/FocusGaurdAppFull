package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.content.ContentResolver
import android.provider.Settings
import android.util.Log
import com.focusguard.app.R
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.domain.policy.DateTimeSettingsDecision
import com.focusguard.app.domain.policy.DateTimeSettingsPolicy
import com.focusguard.app.domain.usecase.ShouldBlockDateTimeSettingsUseCase
import com.focusguard.app.service.utils.AccessibilityScreenSnapshot
import com.focusguard.app.service.utils.DateTimeSettingsScreenMatcher
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:Settings"

/**
 * Guards system Date & time settings while protection or a Deep Focus session is active and
 * automatic time (`Settings.Global.AUTO_TIME`) is enabled. Reads `AUTO_TIME` only after the
 * screen matches so normal Settings navigation incurs zero extra IPC.
 */
@Singleton
class DateTimeSettingsGuardHandler @Inject constructor(
    private val shouldBlockDateTimeSettingsUseCase: ShouldBlockDateTimeSettingsUseCase,
    private val sessionBlockManager: SessionBlockManager
) {
    private var lastDateTimeBlockTimestamp: Long = 0L

    fun process(
        service: AccessibilityService,
        screenSnapshot: AccessibilityScreenSnapshot,
        pkg: String,
        className: String,
        isAuthorizedTeardown: Boolean,
        nowRealtime: Long,
        getCachedAppLabel: (String) -> String,
        onHandleSecurityTamper: (reason: BlockReason, customToastMessage: String?) -> Unit
    ): Boolean {
        if (!DateTimeSettingsScreenMatcher.isDateTimeSettingsScreen(screenSnapshot)) {
            return false
        }
        val autoTimeEnabled = isAutoTimeEnabled(service.contentResolver)
        val decision = shouldBlockDateTimeSettingsUseCase(
            isDeepFocusSessionActive = sessionBlockManager.isSessionCurrentlyActive(),
            isAutoTimeEnabled = autoTimeEnabled,
            isAuthorizedTeardown = isAuthorizedTeardown,
            isDateTimeScreen = true
        )
        if (decision !is DateTimeSettingsDecision.Block) return false

        if (DateTimeSettingsPolicy.isBlockDue(lastDateTimeBlockTimestamp, nowRealtime, Timings.TRANSITION_DEBOUNCE_MS)) {
            lastDateTimeBlockTimestamp = nowRealtime
            Log.w(TAG, "BLOCKING Date & time settings screen (cls: $className)")
            onHandleSecurityTamper(
                BlockReason.SettingsTamper.DateTimeSettingsBlocked(
                    sourceApp = TriggerAppInfo(pkg, getCachedAppLabel(pkg))
                ),
                service.getString(R.string.toast_date_time_protected)
            )
        } else {
            Log.d(TAG, "Date & time settings block debounced while Settings transitions")
        }
        return true
    }

    private fun isAutoTimeEnabled(contentResolver: ContentResolver): Boolean = try {
        Settings.Global.getInt(contentResolver, Settings.Global.AUTO_TIME, 1) == 1
    } catch (e: Exception) {
        Log.w(TAG, "Unable to read Settings.Global.AUTO_TIME; failing open to avoid user trap", e)
        false
    }
}
