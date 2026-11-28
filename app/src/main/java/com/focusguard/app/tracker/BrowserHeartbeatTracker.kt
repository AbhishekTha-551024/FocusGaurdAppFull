package com.focusguard.app.tracker

import android.content.Context
import android.os.PowerManager
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.blockers.ReelBlocker
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.data.repository.isShortFormContentBlocked
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.service.handlers.ContentViolationEvaluator
import com.focusguard.app.service.handlers.ReelDetectionHandler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "BrowserHeartbeat"

/**
 * Active background scanner (500ms for short-video targets, 1000ms for browsers)
 * emitting typed [BlockReason] events with zero persistent/log leak of matched text.
 */
@Singleton
class BrowserHeartbeatTracker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val browserUrlTracker: BrowserUrlTracker,
    private val repository: FocusGuardRepository,
    private val reelBlocker: ReelBlocker,
    private val contentEvaluator: ContentViolationEvaluator
) {
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private var heartbeatJob: Job? = null
    private var activePackage: String? = null

    fun startHeartbeat(
        scope: CoroutineScope,
        packageName: String,
        appLabelProvider: (String) -> String,
        isOverlayShowing: () -> Boolean,
        rootProvider: () -> AccessibilityNodeInfo?,
        onViolation: (BlockReason) -> Unit
    ) {
        if (heartbeatJob?.isActive == true && activePackage == packageName) {
            return
        }

        stopHeartbeat()
        activePackage = packageName

        val isReelsOrShorts = reelBlocker.isTargetPackage(packageName)
        val sweepInterval = if (isReelsOrShorts) 500L else 1000L

        heartbeatJob = scope.launch(Dispatchers.Default) {
            Log.d(TAG, "Started ${sweepInterval}ms active heartbeat for $packageName")
            while (isActive && activePackage == packageName) {
                delay(sweepInterval)

                if (powerManager?.isInteractive == false || isOverlayShowing()) {
                    continue
                }

                // Vivo SELinux requires rootInActiveWindow calls on the Main thread.
                val rootNode = try {
                    withContext(Dispatchers.Main) { rootProvider() }
                } catch (_: Exception) {
                    null
                } ?: continue

                try {
                    val appLabel = appLabelProvider(packageName)
                    val isPlatformBlocked = repository.isShortFormContentBlocked(packageName)
                    if (reelBlocker.isTargetPackage(packageName) && isPlatformBlocked) {
                        val surface = reelBlocker.detectShortVideoSurface(
                            e = null,
                            rootNode = rootNode,
                            targetPackage = packageName
                        )
                        if (surface != null) {
                            val reason = BlockReason.ReelsOrShortsBlocked(
                                sourceApp = TriggerAppInfo(packageName, appLabel),
                                platform = ReelDetectionHandler.platformForPackage(packageName),
                                surface = surface
                            )
                            Log.i(TAG, "Heartbeat caught short-form surface: ${reason.safeAuditSummary()}")
                            withContext(Dispatchers.Main) { onViolation(reason) }
                            return@launch
                        }
                    }

                    val contentReason = when {
                        browserUrlTracker.isYouTubePackage(packageName) -> {
                            val ytItems = browserUrlTracker.extractYouTubeMetadata(rootNode, null)
                            contentEvaluator.evaluateYouTubeItems(packageName, appLabel, ytItems)
                        }
                        browserUrlTracker.isSupportedBrowser(packageName) -> {
                            val signals = browserUrlTracker.extractTypedBrowserSignals(rootNode, null, packageName)
                            contentEvaluator.evaluateBrowserSignals(packageName, appLabel, signals)
                        }
                        else -> {
                            val query = browserUrlTracker.extractUniversalSearchOrInputQuery(rootNode, null)
                            contentEvaluator.evaluateUniversalQuery(packageName, appLabel, query)
                        }
                    }

                    if (contentReason != null) {
                        Log.i(TAG, "Heartbeat caught content violation: ${contentReason.safeAuditSummary()}")
                        withContext(Dispatchers.Main) { onViolation(contentReason) }
                        return@launch
                    }
                } finally {
                    com.focusguard.app.utils.SafeNodeUtils.safeRecycle(rootNode)
                }
            }
        }
    }

    fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        activePackage = null
    }
}
