package com.focusguard.app.feature.settings.data.repository

import android.content.Context
import com.focusguard.app.worker.PendingChangeApplyWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
open class DelayWorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    open fun scheduleDelay(
        delayMs: Long,
        changeId: Long,
        replace: Boolean,
        appendIfRunning: Boolean = false
    ) {
        PendingChangeApplyWorker.scheduleDelayWork(
            context = context,
            delayMs = delayMs,
            changeId = changeId,
            replace = replace,
            appendIfRunning = appendIfRunning
        )
    }

    open fun cancel(changeId: Long) {
        PendingChangeApplyWorker.cancelWork(context, changeId)
    }
}
