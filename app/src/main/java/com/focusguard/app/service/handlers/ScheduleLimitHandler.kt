package com.focusguard.app.service.handlers

import android.util.Log
import com.focusguard.app.data.repository.AccessDecision
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.TriggerAppInfo
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FocusGuardService"

@Singleton
class ScheduleLimitHandler @Inject constructor(
    private val repository: FocusGuardRepository
) {
    suspend fun handleScheduleOrLimit(
        pkg: String,
        appLabel: String,
        liveSessionMs: Long,
        isOverlayShowing: () -> Boolean,
        getLastBlockTimestamp: () -> Long,
        clock: () -> Long,
        onUpdateLastBlockTimestamp: (Long) -> Unit,
        onTriggerBlock: (BlockReason) -> Unit,
        onStartForegroundPolling: (pkg: String, appLabel: String) -> Unit
    ) {
        val appInfo = TriggerAppInfo(pkg, appLabel)
        when (val decision = repository.evaluateAccess(pkg, appLabel, liveSessionMs)) {
            is AccessDecision.BlockedBySchedule -> {
                if (isOverlayShowing() || (clock() - getLastBlockTimestamp() < 1500L)) return
                onUpdateLastBlockTimestamp(clock())
                Log.i(TAG, "Focus Schedule block triggered for $pkg: '${decision.scheduleTitle}'")
                onTriggerBlock(
                    BlockReason.ScheduleBlock(
                        sourceApp = appInfo,
                        scheduleName = decision.scheduleTitle,
                        endsAtHour24 = decision.endMinuteOfDay / 60,
                        endsAtMinute = decision.endMinuteOfDay % 60
                    )
                )
            }
            is AccessDecision.BlockedByTimeLimit -> {
                repository.markTimeLimitExceeded(pkg)
                if (isOverlayShowing() || (clock() - getLastBlockTimestamp() < 1500L)) return
                onUpdateLastBlockTimestamp(clock())
                Log.i(TAG, "Time Limit block triggered for $pkg: ${decision.usedMinutes}/${decision.limitMinutes}m")
                onTriggerBlock(
                    BlockReason.TimeLimitReached(
                        sourceApp = appInfo,
                        limitMinutes = decision.limitMinutes,
                        usedMinutes = decision.usedMinutes,
                        resetsAtEpochMs = 0L
                    )
                )
            }
            is AccessDecision.BlockedByAppBlocker -> {
                if (isOverlayShowing() || (clock() - getLastBlockTimestamp() < 1500L)) return
                onUpdateLastBlockTimestamp(clock())
                Log.i(TAG, "Hard App Blocker triggered for $pkg")
                onTriggerBlock(BlockReason.HardBlockedApp(sourceApp = appInfo))
            }
            AccessDecision.Allowed -> {
                onStartForegroundPolling(pkg, appLabel)
            }
        }
    }
}
