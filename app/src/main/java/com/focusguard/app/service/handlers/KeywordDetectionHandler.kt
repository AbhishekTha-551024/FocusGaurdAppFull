package com.focusguard.app.service.handlers

import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.service.utils.DebugTraceLog
import com.focusguard.app.tracker.BrowserUrlTracker
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KeywordDetectionHandler @Inject constructor(
    private val browserUrlTracker: BrowserUrlTracker,
    private val repository: FocusGuardRepository,
    private val contentEvaluator: ContentViolationEvaluator
) {
    fun detectAndHandle(
        e: AccessibilityEvent?,
        rootNode: AccessibilityNodeInfo?,
        pkg: String,
        getCachedAppLabel: (String) -> String,
        triggerBlock: (BlockReason) -> Unit
    ): Boolean {
        if (browserUrlTracker.isMessagingOrChatPackage(pkg)) {
            return false
        }

        val appLabel = getCachedAppLabel(pkg)

        if (browserUrlTracker.isYouTubePackage(pkg)) {
            val ytItems = browserUrlTracker.extractYouTubeMetadata(rootNode, e)
            val reason = contentEvaluator.evaluateYouTubeItems(pkg, appLabel, ytItems)
            if (reason != null) {
                logDebugSafe(reason)
                triggerBlock(reason)
                return reason is BlockReason.AdultSite ||
                    (reason is BlockReason.KeywordDetected && reason.ruleCode != null)
            }
        } else if (browserUrlTracker.isSupportedBrowser(pkg)) {
            if (repository.isFastIncognitoBlockEnabled() &&
                browserUrlTracker.isIncognitoOrPrivateTab(rootNode, e, pkg)
            ) {
                val reason = BlockReason.IncognitoBlocked(TriggerAppInfo(pkg, appLabel))
                Log.i(TAG, "Incognito / Private tab blocked in $pkg")
                triggerBlock(reason)
                return true
            }

            val signals = browserUrlTracker.extractTypedBrowserSignals(rootNode, e, pkg)
            val reason = contentEvaluator.evaluateBrowserSignals(pkg, appLabel, signals)
            if (reason != null) {
                logDebugSafe(reason)
                triggerBlock(reason)
                return reason is BlockReason.AdultSite ||
                    (reason is BlockReason.KeywordDetected && reason.ruleCode != null)
            }
        } else {
            val query = browserUrlTracker.extractUniversalSearchOrInputQuery(rootNode, e)
            val reason = contentEvaluator.evaluateUniversalQuery(pkg, appLabel, query)
            if (reason != null) {
                logDebugSafe(reason)
                triggerBlock(reason)
                return reason is BlockReason.AdultSite ||
                    (reason is BlockReason.KeywordDetected && reason.ruleCode != null)
            }
        }
        return false
    }

    private fun logDebugSafe(reason: BlockReason) {
        val audit = reason.safeAuditSummary()
        Log.i(TAG, "Content violation detected: $audit")
        if (BuildConfig.DEBUG && reason !is BlockReason.KeywordDetected) {
            DebugTraceLog.d("Adult.blocked $audit")
        } else if (BuildConfig.DEBUG && reason is BlockReason.KeywordDetected && reason.ruleCode != null) {
            DebugTraceLog.d("Adult.blocked $audit")
        }
    }

    companion object {
        private const val TAG = "FocusGuardService"
    }
}
