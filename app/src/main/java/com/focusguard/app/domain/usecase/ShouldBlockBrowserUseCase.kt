package com.focusguard.app.domain.usecase

import javax.inject.Inject

enum class BrowserSupportTier {
    SUPPORTED,
    UNSUPPORTED,
    UNKNOWN_BROWSER,
    NON_BROWSER
}

sealed interface BrowserBlockDecision {
    data object Allow : BrowserBlockDecision
    data class Block(
        val displayName: String,
        val supportedBrowsersSummary: String
    ) : BrowserBlockDecision
}

/**
 * Pure Kotlin policy deciding whether a foreground package should be blocked as an
 * unsupported browser. Never blocks non-browsers, system WebViews, or Custom Tabs hosts.
 */
class ShouldBlockBrowserUseCase @Inject constructor() {

    operator fun invoke(
        packageName: String,
        displayName: String,
        tier: BrowserSupportTier,
        blockUnsupportedBrowsersEnabled: Boolean,
        isCustomTabOrInAppWebView: Boolean = false
    ): BrowserBlockDecision {
        if (!blockUnsupportedBrowsersEnabled) return BrowserBlockDecision.Allow
        if (packageName.isBlank() || isCustomTabOrInAppWebView) return BrowserBlockDecision.Allow
        return when (tier) {
            BrowserSupportTier.SUPPORTED,
            BrowserSupportTier.NON_BROWSER -> BrowserBlockDecision.Allow
            BrowserSupportTier.UNSUPPORTED,
            BrowserSupportTier.UNKNOWN_BROWSER -> BrowserBlockDecision.Block(
                displayName = displayName.ifBlank { packageName },
                supportedBrowsersSummary = SUPPORTED_BROWSERS_SUMMARY
            )
        }
    }

    companion object {
        const val SUPPORTED_BROWSERS_SUMMARY =
            "Chrome, Firefox, Edge, Brave, Samsung Internet, Opera, DuckDuckGo, Vivaldi"
    }
}
