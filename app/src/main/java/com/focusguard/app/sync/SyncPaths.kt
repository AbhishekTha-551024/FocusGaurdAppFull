package com.focusguard.app.sync

/**
 * SyncPaths
 * =========
 * Authoritative Firestore collection, document, and field name constants for Cloud Sync.
 * Values are strictly immutable and identical to Firestore wire-schema.
 */
object SyncPaths {

    // Top-level collections & subcollections
    const val COLLECTION_USERS = "users"
    const val COLLECTION_APP_BLOCKLIST = "app_blocklist"
    const val COLLECTION_BLOCKED_KEYWORDS = "blocked_keywords"
    const val COLLECTION_KEYWORDS_LEGACY = "keywords"
    const val COLLECTION_MINDFUL_APPS = "mindful_apps"
    const val COLLECTION_SCHEDULES = "schedules"
    const val COLLECTION_TIME_LIMITS = "time_limits"
    const val COLLECTION_ACCOUNTABILITY = "accountability"
    const val DOCUMENT_ACCOUNTABILITY_SETTINGS = "settings"
    const val COLLECTION_BACKUP = "backup"
    const val DOCUMENT_BACKUP_PREFERENCES = "preferences"
    const val DOCUMENT_BACKUP_STATS = "stats"

    /**
     * Device-keyed commitment records: `device_locks/{reinstallStableDeviceId}`.
     * Outside the `users/{uid}` tree on purpose — a timed uninstall lock is owed by the DEVICE, so
     * it must be found before (and independently of) any account signing in.
     */
    const val COLLECTION_DEVICE_LOCKS = "device_locks"

    // Common fields
    const val FIELD_PACKAGE_NAME = "packageName"
    const val FIELD_APP_NAME = "appName"
    const val FIELD_DATE_ADDED = "dateAdded"
    const val FIELD_UPDATED_AT = "updatedAt"
    const val FIELD_CREATED_AT = "createdAt"
    const val FIELD_IS_ENABLED = "isEnabled"

    // App Blocklist fields
    const val FIELD_IS_AUTO_BLOCKED_UNSUPPORTED_BROWSER = "isAutoBlockedUnsupportedBrowser"
    const val FIELD_IS_AUTO_BLOCKED_NEW_INSTALL = "isAutoBlockedNewInstall"

    // Keyword fields
    const val FIELD_KEYWORD = "keyword"

    // Mindful Apps fields
    const val FIELD_DEFAULT_ALLOWANCE_MINUTES = "defaultAllowanceMinutes"

    // Schedule fields
    const val FIELD_SCHEDULE_ID = "id"
    const val FIELD_TITLE = "title"
    const val FIELD_DAYS_OF_WEEK_MASK = "daysOfWeekMask"
    const val FIELD_START_MINUTE_OF_DAY = "startMinuteOfDay"
    const val FIELD_END_MINUTE_OF_DAY = "endMinuteOfDay"

    // Time Limit fields
    const val FIELD_DAILY_LIMIT_MINUTES = "dailyLimitMinutes"
    const val FIELD_DATE_CONFIGURED = "dateConfigured"

    // Accountability Settings fields
    const val FIELD_IS_CHALLENGE_ACTIVE = "isChallengeActive"
    const val FIELD_CHALLENGE_TYPE = "challengeType"
    const val FIELD_COMMITMENT_SENTENCE = "commitmentSentence"
    const val FIELD_TIME_DELAY_HOURS = "timeDelayHours"

    // Device Lock fields (device_locks/{deviceId})
    const val FIELD_DEVICE_ID = "deviceId"
    const val FIELD_IS_TIMED_LOCK_ACTIVE = "isTimedLockActive"
    const val FIELD_LOCK_DAYS = "days"
    const val FIELD_EXPIRY_WALL_MS = "expiryWallMs"
    const val FIELD_RECORDED_AT_MS = "recordedAtMs"

    // Backup Preferences fields (users/{uid}/backup/preferences)
    const val FIELD_SHORTS_REELS_BLOCK_ENABLED = "shortsReelsBlockEnabled"
    const val FIELD_INSTAGRAM_REELS_BLOCK_ENABLED = "instagramReelsBlockEnabled"
    const val FIELD_FACEBOOK_REELS_BLOCK_ENABLED = "facebookReelsBlockEnabled"
    const val FIELD_YOUTUBE_SHORTS_BLOCK_ENABLED = "youtubeShortsBlockEnabled"
    const val FIELD_INCOGNITO_BLOCK_ENABLED = "incognitoBlockEnabled"
    const val FIELD_BLOCK_UNSUPPORTED_BROWSERS_ENABLED = "blockUnsupportedBrowsersEnabled"
    const val FIELD_ADULT_CONTENT_BLOCK_ENABLED = "adultContentBlockEnabled"
    const val FIELD_SHOW_EXACT_MATCHED_WORD = "showExactMatchedWord"
    const val FIELD_AUTO_BLOCK_NEW_APPS = "autoBlockNewApps"
    const val FIELD_OVERLAY_PRESET_ID = "overlayPresetId"
    const val FIELD_OVERLAY_DIM_ALPHA = "overlayDimAlpha"
    const val FIELD_CUSTOM_BLOCK_MESSAGE = "customBlockMessage"
    const val FIELD_SHOW_BLOCK_MESSAGE = "showBlockMessage"
    const val FIELD_SHOW_BLOCK_DETAILS = "showBlockDetails"
    const val FIELD_BLOCK_COUNTDOWN_SECONDS = "blockCountdownSeconds"
    const val FIELD_THEME_MODE = "themeMode"
    const val FIELD_DIAL_HAPTICS_ENABLED = "dialHapticsEnabled"
    const val FIELD_DIAL_SOUND_ENABLED = "dialSoundEnabled"
    const val FIELD_MINDFUL_BREATH_SECONDS = "mindfulBreathSeconds"
    const val FIELD_SESSION_SUITCASE_PACKAGES = "sessionSuitcasePackages"
    const val FIELD_DAILY_QUOTES_ENABLED = "dailyQuotesEnabled"
    const val FIELD_DAILY_QUOTES_CATEGORY = "dailyQuotesCategory"
    const val FIELD_SAVED_QUOTE_IDS = "savedQuoteIds"

    // Backup Stats fields (users/{uid}/backup/stats)
    const val FIELD_TOTAL_FOCUS_SESSIONS_COMPLETED = "totalFocusSessionsCompleted"
    const val FIELD_TOTAL_FOCUS_MINUTES_COMPLETED = "totalFocusMinutesCompleted"
}

