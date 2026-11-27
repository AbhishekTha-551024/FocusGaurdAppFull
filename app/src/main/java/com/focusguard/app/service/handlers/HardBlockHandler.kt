package com.focusguard.app.service.handlers

import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.engine.BlockDecisionEngine
import com.focusguard.app.core.engine.RulesSnapshotHolder
import com.focusguard.app.core.model.BlockDecision
import com.focusguard.app.core.model.EventContext
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.usage.ScheduleEvaluator
import javax.inject.Inject
import javax.inject.Singleton

sealed interface HardBlockResult {
    data object CallSurfaceAllowed : HardBlockResult

    data class Block(
        val blockReason: BlockReason,
        val isLimit: Boolean,
        val isSched: Boolean
    ) : HardBlockResult

    data object Clear : HardBlockResult
}

@Singleton
class HardBlockHandler @Inject constructor(
    private val repository: FocusGuardRepository,
    private val scheduleEvaluator: ScheduleEvaluator,
    private val blockDecisionEngine: BlockDecisionEngine,
    private val rulesSnapshotHolder: RulesSnapshotHolder,
    private val sessionBlockManager: SessionBlockManager
) {
    fun checkHardBlock(
        pkg: String,
        className: String,
        eventType: Int,
        nowRealtime: Long,
        blockedPackages: Set<String>,
        getCachedAppLabel: (String) -> String
    ): HardBlockResult {
        if (sessionBlockManager.isCriticalCallSurface(pkg)) {
            return HardBlockResult.CallSurfaceAllowed
        }

        val eventContext = EventContext(
            packageName = pkg,
            className = className,
            eventType = eventType,
            monotonicTimeMs = nowRealtime
        )
        val engineDecision = blockDecisionEngine.evaluate(eventContext, rulesSnapshotHolder.current)
        val isEngineBlocked = engineDecision is BlockDecision.Block
        val isHardBlocked = isEngineBlocked || blockedPackages.contains(pkg) || blockedPackages.contains(pkg.lowercase()) || repository.isFastBlockedApp(pkg)
        val isTimeLimitExceeded = repository.isFastTimeLimitExceeded(pkg)
        val activeSchedules = repository.getFastActiveSchedules()
        val scheduleBlock = if (activeSchedules.isNotEmpty()) {
            scheduleEvaluator.isBlockedBySchedule(
                packageName = pkg,
                schedules = activeSchedules
            )
        } else null

        if (isHardBlocked || isTimeLimitExceeded || scheduleBlock != null) {
            val appLabel = getCachedAppLabel(pkg)
            val appInfo = TriggerAppInfo(pkg, appLabel)
            val isLimit = !isHardBlocked && isTimeLimitExceeded && scheduleBlock == null
            val isSched = scheduleBlock != null && !isHardBlocked
            val limitMins = if (isLimit) {
                repository.getFastTimeLimits()[pkg.lowercase()]?.dailyLimitMinutes ?: 0
            } else 0

            val reason: BlockReason = when {
                scheduleBlock != null && !isHardBlocked -> BlockReason.ScheduleBlock(
                    sourceApp = appInfo,
                    scheduleName = scheduleBlock.scheduleTitle,
                    endsAtHour24 = scheduleBlock.endMinute / 60,
                    endsAtMinute = scheduleBlock.endMinute % 60
                )
                isLimit -> BlockReason.TimeLimitReached(
                    sourceApp = appInfo,
                    limitMinutes = limitMins,
                    usedMinutes = null,
                    resetsAtEpochMs = 0L
                )
                else -> BlockReason.HardBlockedApp(sourceApp = appInfo)
            }

            return HardBlockResult.Block(
                blockReason = reason,
                isLimit = isLimit,
                isSched = isSched
            )
        }

        return HardBlockResult.Clear
    }
}
