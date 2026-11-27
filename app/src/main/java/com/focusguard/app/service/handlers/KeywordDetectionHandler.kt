package com.focusguard.app.service.handlers

import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.blockers.AdultContentShield
import com.focusguard.app.blockers.KeywordBlocker
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.usecase.AdultScreenSurface
import com.focusguard.app.overlay.manager.OverlayBlockType
import com.focusguard.app.service.utils.DebugTraceLog
import com.focusguard.app.tracker.BrowserUrlTracker
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KeywordDetectionHandler @Inject constructor(
    private val browserUrlTracker: BrowserUrlTracker,
    private val repository: FocusGuardRepository,
    private val adultContentShield: AdultContentShield,
    private val keywordBlocker: KeywordBlocker
) {
    fun detectAndHandle(
        e: AccessibilityEvent?,
        rootNode: AccessibilityNodeInfo?,
        pkg: String,
        getCachedAppLabel: (String) -> String,
        triggerBlock: (sourcePackage: String, reason: String, blockType: OverlayBlockType, targetName: String, description: String) -> Unit
    ): Boolean {
        if (browserUrlTracker.isMessagingOrChatPackage(pkg)) {
            return false
        }

        if (browserUrlTracker.isYouTubePackage(pkg)) {
            val ytItems = browserUrlTracker.extractYouTubeMetadata(rootNode, e)
            for (item in ytItems) {
                if (item.text.length >= 2) {
                    if (repository.isFastAdultContentBlockEnabled()) {
                        val surface = when (item.type) {
                            BrowserUrlTracker.YouTubeContentType.SEARCH_QUERY -> AdultScreenSurface.SEARCH_BOX
                            BrowserUrlTracker.YouTubeContentType.SEARCH_SUGGESTION -> AdultScreenSurface.AUTOCOMPLETE_OR_VOICE
                            else -> AdultScreenSurface.YOUTUBE_METADATA
                        }
                        val adultViolation = adultContentShield.checkViolation(item.text, surface)
                        if (adultViolation != null) {
                            Log.i(TAG, "Adult violation blocked in $pkg rule=${adultViolation.ruleCode}")
                            DebugTraceLog.d("Adult.blocked pkg=$pkg cat=${adultViolation.category} rule=${adultViolation.ruleCode}")
                            triggerBlock(
                                pkg,
                                "Adult Content Blocked (${adultViolation.ruleCode})",
                                OverlayBlockType.KEYWORD_BLOCK,
                                "Adult Content Shield",
                                adultViolation.reason
                            )
                            return true
                        }
                    }
                    val matchedKeyword = keywordBlocker.isViolationDetectedSync(item.text)
                    if (matchedKeyword != null) {
                        val (blockReason, blockDesc) = when (item.type) {
                            BrowserUrlTracker.YouTubeContentType.CHANNEL_NAME ->
                                "YouTube Channel Blocked: '$matchedKeyword'" to
                                "Videos from channel '$matchedKeyword' are blocked to protect your focus."
                            BrowserUrlTracker.YouTubeContentType.VIDEO_TITLE ->
                                "YouTube Video Blocked: '$matchedKeyword'" to
                                "The video containing '$matchedKeyword' in its title is blocked to protect your focus."
                            BrowserUrlTracker.YouTubeContentType.DESCRIPTION ->
                                "YouTube Description Blocked: '$matchedKeyword'" to
                                "Video with description containing '$matchedKeyword' is blocked to protect your focus."
                            BrowserUrlTracker.YouTubeContentType.SEARCH_QUERY ->
                                "YouTube Search Blocked: '$matchedKeyword'" to
                                "Searching for '$matchedKeyword' is blocked in YouTube to protect your focus."
                            BrowserUrlTracker.YouTubeContentType.SEARCH_SUGGESTION ->
                                "YouTube Suggestion Blocked: '$matchedKeyword'" to
                                "Search suggestion containing '$matchedKeyword' was blocked to protect your focus."
                        }
                        Log.i(TAG, "YouTube keyword violation detected in $pkg")
                        triggerBlock(
                            pkg,
                            blockReason,
                            OverlayBlockType.KEYWORD_BLOCK,
                            matchedKeyword,
                            blockDesc
                        )
                        break
                    }
                }
            }
        } else if (browserUrlTracker.isSupportedBrowser(pkg)) {
            if (repository.isFastIncognitoBlockEnabled() &&
                browserUrlTracker.isIncognitoOrPrivateTab(rootNode, e, pkg)
            ) {
                Log.i(TAG, "Incognito / Private tab blocked in $pkg")
                triggerBlock(
                    pkg,
                    "Incognito Mode Blocked",
                    OverlayBlockType.INCOGNITO_BLOCK,
                    "Incognito Mode",
                    "Private and Incognito browsing is blocked by FocusGuard to keep you accountable."
                )
                return true
            }

            val browserStrings = browserUrlTracker.extractBrowserStrings(rootNode, e, pkg)
            for (str in browserStrings) {
                if (str.length >= 2) {
                    if (repository.isFastAdultContentBlockEnabled()) {
                        val adultViolation = adultContentShield.checkViolation(str, AdultScreenSurface.BROWSER_URL)
                        if (adultViolation != null) {
                            Log.i(TAG, "Browser adult violation blocked in $pkg rule=${adultViolation.ruleCode}")
                            DebugTraceLog.d("Adult.blocked pkg=$pkg cat=${adultViolation.category} rule=${adultViolation.ruleCode}")
                            triggerBlock(
                                pkg,
                                "Adult Content Blocked (${adultViolation.ruleCode})",
                                OverlayBlockType.KEYWORD_BLOCK,
                                "Adult Content Shield",
                                adultViolation.reason
                            )
                            return true
                        }
                    }
                    val matchedKeyword = keywordBlocker.isViolationDetectedSync(str)
                    if (matchedKeyword != null) {
                        Log.i(TAG, "Browser keyword violation detected in $pkg")
                        triggerBlock(
                            pkg,
                            "Website/Search Blocked: '$matchedKeyword'",
                            OverlayBlockType.KEYWORD_BLOCK,
                            matchedKeyword,
                            "Access to '$matchedKeyword' is blocked across all browsers."
                        )
                        break
                    }
                }
            }
        } else {
            val queryToInspect = browserUrlTracker.extractUniversalSearchOrInputQuery(rootNode, e)
            if (!queryToInspect.isNullOrBlank() && queryToInspect.length >= 2) {
                if (repository.isFastAdultContentBlockEnabled()) {
                    val adultViolation = adultContentShield.checkViolation(queryToInspect, AdultScreenSurface.SEARCH_BOX)
                    if (adultViolation != null) {
                        Log.i(TAG, "Search adult violation blocked in $pkg rule=${adultViolation.ruleCode}")
                        DebugTraceLog.d("Adult.blocked pkg=$pkg cat=${adultViolation.category} rule=${adultViolation.ruleCode}")
                        triggerBlock(
                            pkg,
                            "Adult Search Blocked (${adultViolation.ruleCode})",
                            OverlayBlockType.KEYWORD_BLOCK,
                            "Adult Content Shield",
                            adultViolation.reason
                        )
                        return true
                    }
                }
                val matchedKeyword = keywordBlocker.isViolationDetectedSync(queryToInspect)
                if (matchedKeyword != null) {
                    val appLabel = getCachedAppLabel(pkg)
                    Log.i(TAG, "Universal search keyword violation detected in $appLabel ($pkg)")
                    triggerBlock(
                        pkg,
                        "Keyword Blocked in $appLabel: '$matchedKeyword'",
                        OverlayBlockType.KEYWORD_BLOCK,
                        matchedKeyword,
                        "Searching for or typing '$matchedKeyword' is blocked in $appLabel."
                    )
                }
            }
        }
        return false
    }

    companion object {
        private const val TAG = "FocusGuardService"
    }
}

