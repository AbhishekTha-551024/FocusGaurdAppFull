package com.focusguard.app.domain.repository

import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.DelayStatus

/**
 * Pure domain gateway for queueing, checking, and cancelling Delay (Waiting) challenge requests.
 */
interface DelayChallengeGateway {
    suspend fun requiredDelayDurationMs(): Long
    suspend fun evaluateDelayStatus(changeType: ChangeType, targetId: String): DelayStatus
    suspend fun requestDelayChange(
        changeType: ChangeType,
        targetId: String,
        targetName: String,
        targetPayload: String? = null
    ): DelayStatus
    suspend fun cancelPendingChange(id: Long)
    suspend fun reconcilePendingChanges(
        rescheduleUnmatured: Boolean = false,
        fromWorker: Boolean = false
    )
}
