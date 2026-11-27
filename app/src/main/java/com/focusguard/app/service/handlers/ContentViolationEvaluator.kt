package com.focusguard.app.service.handlers

import com.focusguard.app.blockers.AdultContentShield
import com.focusguard.app.blockers.KeywordBlocker
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.AdultSiteCategory
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.KeywordMatchSource
import com.focusguard.app.domain.model.MatchSurface
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.domain.usecase.AdultScreenSurface
import com.focusguard.app.tracker.BrowserTextSignal
import com.focusguard.app.tracker.BrowserUrlTracker
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared in-memory evaluator mapping YouTube, browser, and search-box text signals to
 * strongly-typed [BlockReason] instances without logging or persisting matched text.
 */
@Singleton
class ContentViolationEvaluator @Inject constructor(
    private val repository: FocusGuardRepository,
    private val adultContentShield: AdultContentShield,
    private val keywordBlocker: KeywordBlocker
) {
    fun evaluateYouTubeItems(
        pkg: String,
        appLabel: String,
        items: List<BrowserUrlTracker.YouTubeContentItem>
    ): BlockReason? {
        val appInfo = TriggerAppInfo(pkg, appLabel)
        val adultEnabled = repository.isFastAdultContentBlockEnabled()
        for (item in items) {
            if (item.text.length < 2) continue
            val surface = youtubeSurface(item.type)
            if (adultEnabled) {
                val adultSurface = when (item.type) {
                    BrowserUrlTracker.YouTubeContentType.SEARCH_QUERY -> AdultScreenSurface.SEARCH_BOX
                    BrowserUrlTracker.YouTubeContentType.SEARCH_SUGGESTION -> AdultScreenSurface.AUTOCOMPLETE_OR_VOICE
                    else -> AdultScreenSurface.YOUTUBE_METADATA
                }
                checkAdultSignal(appInfo, surface, adultSurface, item.text)?.let { return it }
            }
            val matched = keywordBlocker.isViolationDetectedSync(item.text)
            if (matched != null) {
                return BlockReason.KeywordDetected(
                    surface = surface,
                    sourceApp = appInfo,
                    matchSource = KeywordMatchSource.USER_KEYWORD,
                    matchedDisplay = matched
                )
            }
        }
        return null
    }

    fun evaluateBrowserSignals(
        pkg: String,
        appLabel: String,
        signals: List<BrowserTextSignal>
    ): BlockReason? {
        val appInfo = TriggerAppInfo(pkg, appLabel)
        val adultEnabled = repository.isFastAdultContentBlockEnabled()
        for (signal in signals) {
            if (signal.text.length < 2) continue
            if (adultEnabled) {
                checkAdultSignal(appInfo, signal.surface, adultSurfaceFor(signal.surface), signal.text)
                    ?.let { return it }
            }
            val matched = keywordBlocker.isViolationDetectedSync(signal.text)
            if (matched != null) {
                return BlockReason.KeywordDetected(
                    surface = signal.surface,
                    sourceApp = appInfo,
                    matchSource = KeywordMatchSource.USER_KEYWORD,
                    matchedDisplay = matched
                )
            }
        }
        return null
    }

    fun evaluateUniversalQuery(
        pkg: String,
        appLabel: String,
        query: String?
    ): BlockReason? {
        if (query.isNullOrBlank() || query.length < 2) return null
        val appInfo = TriggerAppInfo(pkg, appLabel)
        if (repository.isFastAdultContentBlockEnabled()) {
            checkAdultSignal(appInfo, MatchSurface.SEARCH_FIELD, AdultScreenSurface.SEARCH_BOX, query)
                ?.let { return it }
        }
        val matched = keywordBlocker.isViolationDetectedSync(query)
        if (matched != null) {
            return BlockReason.KeywordDetected(
                surface = MatchSurface.SEARCH_FIELD,
                sourceApp = appInfo,
                matchSource = KeywordMatchSource.USER_KEYWORD,
                matchedDisplay = matched
            )
        }
        return null
    }

    private fun checkAdultSignal(
        appInfo: TriggerAppInfo,
        surface: MatchSurface,
        adultSurface: AdultScreenSurface,
        text: String
    ): BlockReason? {
        val violation = adultContentShield.checkViolation(text, adultSurface) ?: return null
        return when (violation.category) {
            "ADULT_TLD" -> BlockReason.AdultSite(
                surface = surface,
                sourceApp = appInfo,
                category = AdultSiteCategory.ADULT_TLD,
                matchedHostDisplay = violation.transientMatchedTerm
            )
            "ADULT_DOMAIN" -> BlockReason.AdultSite(
                surface = surface,
                sourceApp = appInfo,
                category = if (violation.ruleCode == "DEBUG_TEST_DOMAIN") {
                    AdultSiteCategory.DEBUG_TEST_DOMAIN
                } else {
                    AdultSiteCategory.ADULT_DOMAIN
                },
                matchedHostDisplay = violation.transientMatchedTerm
            )
            else -> BlockReason.KeywordDetected(
                surface = surface,
                sourceApp = appInfo,
                matchSource = KeywordMatchSource.BUILT_IN_ADULT_PROFILE,
                matchedDisplay = violation.transientMatchedTerm,
                ruleCode = violation.ruleCode
            )
        }
    }

    companion object {
        internal fun youtubeSurface(type: BrowserUrlTracker.YouTubeContentType): MatchSurface = when (type) {
            BrowserUrlTracker.YouTubeContentType.SEARCH_QUERY -> MatchSurface.SEARCH_FIELD
            BrowserUrlTracker.YouTubeContentType.SEARCH_SUGGESTION -> MatchSurface.AUTOCOMPLETE
            BrowserUrlTracker.YouTubeContentType.DESCRIPTION -> MatchSurface.PAGE_TEXT
            BrowserUrlTracker.YouTubeContentType.CHANNEL_NAME,
            BrowserUrlTracker.YouTubeContentType.VIDEO_TITLE -> MatchSurface.PAGE_TITLE
        }

        internal fun adultSurfaceFor(surface: MatchSurface): AdultScreenSurface = when (surface) {
            MatchSurface.URL_BAR -> AdultScreenSurface.BROWSER_URL
            MatchSurface.SEARCH_FIELD -> AdultScreenSurface.SEARCH_BOX
            MatchSurface.AUTOCOMPLETE -> AdultScreenSurface.AUTOCOMPLETE_OR_VOICE
            MatchSurface.PAGE_TITLE -> AdultScreenSurface.BROWSER_TITLE
            MatchSurface.PAGE_TEXT -> AdultScreenSurface.BROWSER_PAGE_TEXT
        }
    }
}
