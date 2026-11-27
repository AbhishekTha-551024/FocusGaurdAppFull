package com.focusguard.app.service.handlers

import android.util.Log
import com.focusguard.app.BuildConfig
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.usecase.BrowserBlockDecision
import com.focusguard.app.domain.usecase.ShouldBlockBrowserUseCase
import com.focusguard.app.service.utils.DebugTraceLog
import com.focusguard.app.tracker.BrowserDiscoveryManager
import javax.inject.Inject
import javax.inject.Singleton

data class UnsupportedBrowserAction(
    val appLabel: String,
    val supportedBrowsersSummary: String
)

/**
 * Browser quarantine layer.
 * Uses cached PackageManager browser discovery + [ShouldBlockBrowserUseCase] with zero Binder IPC
 * on the accessibility thread.
 */
@Singleton
class BrowserGuardHandler @Inject constructor(
    private val repository: FocusGuardRepository,
    private val browserDiscoveryManager: BrowserDiscoveryManager,
    private val shouldBlockBrowserUseCase: ShouldBlockBrowserUseCase
) {
    fun checkUnsupportedBrowser(
        pkg: String,
        getCachedAppLabel: (String) -> String
    ): UnsupportedBrowserAction? {
        val tier = browserDiscoveryManager.classify(pkg)
        val label = getCachedAppLabel(pkg)
        val decision = shouldBlockBrowserUseCase(
            packageName = pkg,
            displayName = label,
            tier = tier,
            blockUnsupportedBrowsersEnabled = repository.isFastBlockUnsupportedBrowsersEnabled()
        )
        return when (decision) {
            BrowserBlockDecision.Allow -> null
            is BrowserBlockDecision.Block -> {
                Log.i(TAG, "Unsupported browser blocked: $pkg (${decision.displayName}) tier=$tier")
                if (BuildConfig.DEBUG) DebugTraceLog.d("Browser.blocked pkg=$pkg tier=$tier")
                UnsupportedBrowserAction(
                    appLabel = decision.displayName,
                    supportedBrowsersSummary = decision.supportedBrowsersSummary
                )
            }
        }
    }

    companion object {
        private const val TAG = "FocusGuardService"
    }
}
