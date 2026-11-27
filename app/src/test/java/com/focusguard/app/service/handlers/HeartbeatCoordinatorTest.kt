package com.focusguard.app.service.handlers

import com.focusguard.app.blockers.ReelBlocker
import com.focusguard.app.domain.model.MatchSurface
import com.focusguard.app.domain.model.ShortVideoPlatform
import com.focusguard.app.domain.usecase.AdultScreenSurface
import com.focusguard.app.tracker.BrowserUrlTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class HeartbeatCoordinatorTest {

    @Test
    fun platformForPackage_mapsAllShortVideoAppsCorrectly() {
        assertEquals(ShortVideoPlatform.INSTAGRAM_REELS, ReelDetectionHandler.platformForPackage(ReelBlocker.INSTAGRAM_PACKAGE))
        assertEquals(ShortVideoPlatform.FACEBOOK_REELS, ReelDetectionHandler.platformForPackage(ReelBlocker.FACEBOOK_PACKAGE))
        assertEquals(ShortVideoPlatform.FACEBOOK_REELS, ReelDetectionHandler.platformForPackage(ReelBlocker.FACEBOOK_LITE_PACKAGE))
        assertEquals(ShortVideoPlatform.YOUTUBE_SHORTS, ReelDetectionHandler.platformForPackage(ReelBlocker.YOUTUBE_PACKAGE))
        assertEquals(ShortVideoPlatform.SNAPCHAT_SPOTLIGHT, ReelDetectionHandler.platformForPackage(ReelBlocker.SNAPCHAT_PACKAGE))
        assertEquals(ShortVideoPlatform.TIKTOK, ReelDetectionHandler.platformForPackage(ReelBlocker.TIKTOK_PACKAGE))
    }

    @Test
    fun youtubeAndBrowserSurfaceMappingsPreserveExactSurfaces() {
        assertEquals(MatchSurface.SEARCH_FIELD, ContentViolationEvaluator.youtubeSurface(BrowserUrlTracker.YouTubeContentType.SEARCH_QUERY))
        assertEquals(MatchSurface.AUTOCOMPLETE, ContentViolationEvaluator.youtubeSurface(BrowserUrlTracker.YouTubeContentType.SEARCH_SUGGESTION))
        assertEquals(MatchSurface.PAGE_TITLE, ContentViolationEvaluator.youtubeSurface(BrowserUrlTracker.YouTubeContentType.VIDEO_TITLE))
        assertEquals(MatchSurface.PAGE_TEXT, ContentViolationEvaluator.youtubeSurface(BrowserUrlTracker.YouTubeContentType.DESCRIPTION))

        assertEquals(AdultScreenSurface.BROWSER_URL, ContentViolationEvaluator.adultSurfaceFor(MatchSurface.URL_BAR))
        assertEquals(AdultScreenSurface.SEARCH_BOX, ContentViolationEvaluator.adultSurfaceFor(MatchSurface.SEARCH_FIELD))
        assertEquals(AdultScreenSurface.AUTOCOMPLETE_OR_VOICE, ContentViolationEvaluator.adultSurfaceFor(MatchSurface.AUTOCOMPLETE))
        assertEquals(AdultScreenSurface.BROWSER_TITLE, ContentViolationEvaluator.adultSurfaceFor(MatchSurface.PAGE_TITLE))
        assertEquals(AdultScreenSurface.BROWSER_PAGE_TEXT, ContentViolationEvaluator.adultSurfaceFor(MatchSurface.PAGE_TEXT))
    }

    @Test
    fun reelBlockerPackageConstants_arePlainStringsUsableInJvm() {
        assertEquals("com.instagram.android", ReelBlocker.INSTAGRAM_PACKAGE)
        assertEquals("com.facebook.katana", ReelBlocker.FACEBOOK_PACKAGE)
        assertEquals("com.facebook.lite", ReelBlocker.FACEBOOK_LITE_PACKAGE)
        assertEquals("com.google.android.youtube", ReelBlocker.YOUTUBE_PACKAGE)
        assertNotNull(ReelBlocker.INSTAGRAM_PACKAGE)
    }
}
