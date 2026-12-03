package com.focusguard.app.sync

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * SyncPathsTest
 * =============
 * Snapshot unit test ensuring Firestore collection, document, and field path constants
 * strictly equal their original wire-format values and can never be altered silently.
 */
class SyncPathsTest {

    @Test
    fun testFirestoreCollectionsAndDocumentsMatchOriginals() {
        assertEquals("users", SyncPaths.COLLECTION_USERS)
        assertEquals("app_blocklist", SyncPaths.COLLECTION_APP_BLOCKLIST)
        assertEquals("blocked_keywords", SyncPaths.COLLECTION_BLOCKED_KEYWORDS)
        assertEquals("keywords", SyncPaths.COLLECTION_KEYWORDS_LEGACY)
        assertEquals("mindful_apps", SyncPaths.COLLECTION_MINDFUL_APPS)
        assertEquals("schedules", SyncPaths.COLLECTION_SCHEDULES)
        assertEquals("time_limits", SyncPaths.COLLECTION_TIME_LIMITS)
        assertEquals("accountability", SyncPaths.COLLECTION_ACCOUNTABILITY)
        assertEquals("settings", SyncPaths.DOCUMENT_ACCOUNTABILITY_SETTINGS)
        assertEquals("backup", SyncPaths.COLLECTION_BACKUP)
        assertEquals("preferences", SyncPaths.DOCUMENT_BACKUP_PREFERENCES)
        assertEquals("stats", SyncPaths.DOCUMENT_BACKUP_STATS)
        assertEquals("device_locks", SyncPaths.COLLECTION_DEVICE_LOCKS)
    }

    @Test
    fun testCommonAndEntityFieldNamesMatchOriginals() {
        // Common
        assertEquals("packageName", SyncPaths.FIELD_PACKAGE_NAME)
        assertEquals("appName", SyncPaths.FIELD_APP_NAME)
        assertEquals("dateAdded", SyncPaths.FIELD_DATE_ADDED)
        assertEquals("updatedAt", SyncPaths.FIELD_UPDATED_AT)
        assertEquals("createdAt", SyncPaths.FIELD_CREATED_AT)
        assertEquals("isEnabled", SyncPaths.FIELD_IS_ENABLED)

        // App Blocklist
        assertEquals("isAutoBlockedUnsupportedBrowser", SyncPaths.FIELD_IS_AUTO_BLOCKED_UNSUPPORTED_BROWSER)
        assertEquals("isAutoBlockedNewInstall", SyncPaths.FIELD_IS_AUTO_BLOCKED_NEW_INSTALL)

        // Keywords
        assertEquals("keyword", SyncPaths.FIELD_KEYWORD)

        // Mindful Apps
        assertEquals("defaultAllowanceMinutes", SyncPaths.FIELD_DEFAULT_ALLOWANCE_MINUTES)

        // Schedules
        assertEquals("id", SyncPaths.FIELD_SCHEDULE_ID)
        assertEquals("title", SyncPaths.FIELD_TITLE)
        assertEquals("daysOfWeekMask", SyncPaths.FIELD_DAYS_OF_WEEK_MASK)
        assertEquals("startMinuteOfDay", SyncPaths.FIELD_START_MINUTE_OF_DAY)
        assertEquals("endMinuteOfDay", SyncPaths.FIELD_END_MINUTE_OF_DAY)

        // Time Limits
        assertEquals("dailyLimitMinutes", SyncPaths.FIELD_DAILY_LIMIT_MINUTES)
        assertEquals("dateConfigured", SyncPaths.FIELD_DATE_CONFIGURED)

        // Accountability
        assertEquals("isChallengeActive", SyncPaths.FIELD_IS_CHALLENGE_ACTIVE)
        assertEquals("challengeType", SyncPaths.FIELD_CHALLENGE_TYPE)
        assertEquals("commitmentSentence", SyncPaths.FIELD_COMMITMENT_SENTENCE)
        assertEquals("timeDelayHours", SyncPaths.FIELD_TIME_DELAY_HOURS)

        // Device Lock (device_locks/{deviceId}) — the reinstall-restore wire schema
        assertEquals("deviceId", SyncPaths.FIELD_DEVICE_ID)
        assertEquals("isTimedLockActive", SyncPaths.FIELD_IS_TIMED_LOCK_ACTIVE)
        assertEquals("days", SyncPaths.FIELD_LOCK_DAYS)
        assertEquals("expiryWallMs", SyncPaths.FIELD_EXPIRY_WALL_MS)
        assertEquals("recordedAtMs", SyncPaths.FIELD_RECORDED_AT_MS)

        // Backup Preferences & Stats
        assertEquals("shortsReelsBlockEnabled", SyncPaths.FIELD_SHORTS_REELS_BLOCK_ENABLED)
        assertEquals("instagramReelsBlockEnabled", SyncPaths.FIELD_INSTAGRAM_REELS_BLOCK_ENABLED)
        assertEquals("facebookReelsBlockEnabled", SyncPaths.FIELD_FACEBOOK_REELS_BLOCK_ENABLED)
        assertEquals("youtubeShortsBlockEnabled", SyncPaths.FIELD_YOUTUBE_SHORTS_BLOCK_ENABLED)
        assertEquals("incognitoBlockEnabled", SyncPaths.FIELD_INCOGNITO_BLOCK_ENABLED)
        assertEquals("blockUnsupportedBrowsersEnabled", SyncPaths.FIELD_BLOCK_UNSUPPORTED_BROWSERS_ENABLED)
        assertEquals("adultContentBlockEnabled", SyncPaths.FIELD_ADULT_CONTENT_BLOCK_ENABLED)
        assertEquals("showExactMatchedWord", SyncPaths.FIELD_SHOW_EXACT_MATCHED_WORD)
        assertEquals("autoBlockNewApps", SyncPaths.FIELD_AUTO_BLOCK_NEW_APPS)
        assertEquals("overlayPresetId", SyncPaths.FIELD_OVERLAY_PRESET_ID)
        assertEquals("overlayDimAlpha", SyncPaths.FIELD_OVERLAY_DIM_ALPHA)
        assertEquals("customBlockMessage", SyncPaths.FIELD_CUSTOM_BLOCK_MESSAGE)
        assertEquals("showBlockMessage", SyncPaths.FIELD_SHOW_BLOCK_MESSAGE)
        assertEquals("showBlockDetails", SyncPaths.FIELD_SHOW_BLOCK_DETAILS)
        assertEquals("blockCountdownSeconds", SyncPaths.FIELD_BLOCK_COUNTDOWN_SECONDS)
        assertEquals("themeMode", SyncPaths.FIELD_THEME_MODE)
        assertEquals("dialHapticsEnabled", SyncPaths.FIELD_DIAL_HAPTICS_ENABLED)
        assertEquals("dialSoundEnabled", SyncPaths.FIELD_DIAL_SOUND_ENABLED)
        assertEquals("mindfulBreathSeconds", SyncPaths.FIELD_MINDFUL_BREATH_SECONDS)
        assertEquals("sessionSuitcasePackages", SyncPaths.FIELD_SESSION_SUITCASE_PACKAGES)
        assertEquals("totalFocusSessionsCompleted", SyncPaths.FIELD_TOTAL_FOCUS_SESSIONS_COMPLETED)
        assertEquals("totalFocusMinutesCompleted", SyncPaths.FIELD_TOTAL_FOCUS_MINUTES_COMPLETED)
    }
}

