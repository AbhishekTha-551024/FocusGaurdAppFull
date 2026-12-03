package com.focusguard.app.sync

import com.focusguard.app.domain.model.QuoteCategory
import com.focusguard.app.domain.model.ThemeMode
import com.focusguard.app.domain.policy.AllowedAppsPolicy
import com.focusguard.app.domain.policy.MindfulTimingPolicy

internal data class BackupPreferencesPayload(
    val shortsReelsEnabled: Boolean = false,
    val instagramReelsEnabled: Boolean = false,
    val facebookReelsEnabled: Boolean = false,
    val youtubeShortsEnabled: Boolean = false,
    val incognitoBlockEnabled: Boolean = false,
    val blockUnsupportedBrowsersEnabled: Boolean = false,
    val adultContentBlockEnabled: Boolean = false,
    val showExactMatchedWord: Boolean = false,
    val autoBlockNewApps: Boolean = false,
    val overlayPresetId: Int = 0,
    val overlayDimAlpha: Float = 0.55f,
    val customBlockMessage: String = "",
    val showBlockMessage: Boolean = true,
    val showBlockDetails: Boolean = true,
    val blockCountdownSeconds: Int = 5,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dialHapticsEnabled: Boolean = true,
    val dialSoundEnabled: Boolean = true,
    val mindfulBreathSeconds: Int = MindfulTimingPolicy.DEFAULT_BREATH_SECONDS,
    val sessionSuitcasePackages: Set<String> = emptySet(),
    val dailyQuotesEnabled: Boolean = false,
    val dailyQuotesCategory: String = QuoteCategory.PRODUCTIVITY.id,
    val savedQuoteIds: Set<String> = emptySet()
) {
    fun toMap(updatedAtMs: Long = System.currentTimeMillis()): Map<String, Any> = hashMapOf(
        SyncPaths.FIELD_SHORTS_REELS_BLOCK_ENABLED to shortsReelsEnabled,
        SyncPaths.FIELD_INSTAGRAM_REELS_BLOCK_ENABLED to instagramReelsEnabled,
        SyncPaths.FIELD_FACEBOOK_REELS_BLOCK_ENABLED to facebookReelsEnabled,
        SyncPaths.FIELD_YOUTUBE_SHORTS_BLOCK_ENABLED to youtubeShortsEnabled,
        SyncPaths.FIELD_INCOGNITO_BLOCK_ENABLED to incognitoBlockEnabled,
        SyncPaths.FIELD_BLOCK_UNSUPPORTED_BROWSERS_ENABLED to blockUnsupportedBrowsersEnabled,
        SyncPaths.FIELD_ADULT_CONTENT_BLOCK_ENABLED to adultContentBlockEnabled,
        SyncPaths.FIELD_SHOW_EXACT_MATCHED_WORD to showExactMatchedWord,
        SyncPaths.FIELD_AUTO_BLOCK_NEW_APPS to autoBlockNewApps,
        SyncPaths.FIELD_OVERLAY_PRESET_ID to overlayPresetId,
        SyncPaths.FIELD_OVERLAY_DIM_ALPHA to overlayDimAlpha.toDouble(),
        SyncPaths.FIELD_CUSTOM_BLOCK_MESSAGE to customBlockMessage,
        SyncPaths.FIELD_SHOW_BLOCK_MESSAGE to showBlockMessage,
        SyncPaths.FIELD_SHOW_BLOCK_DETAILS to showBlockDetails,
        SyncPaths.FIELD_BLOCK_COUNTDOWN_SECONDS to blockCountdownSeconds,
        SyncPaths.FIELD_THEME_MODE to themeMode.storageKey,
        SyncPaths.FIELD_DIAL_HAPTICS_ENABLED to dialHapticsEnabled,
        SyncPaths.FIELD_DIAL_SOUND_ENABLED to dialSoundEnabled,
        SyncPaths.FIELD_MINDFUL_BREATH_SECONDS to mindfulBreathSeconds,
        SyncPaths.FIELD_SESSION_SUITCASE_PACKAGES to sanitizeSuitcase(sessionSuitcasePackages).toList().sorted(),
        SyncPaths.FIELD_DAILY_QUOTES_ENABLED to dailyQuotesEnabled,
        SyncPaths.FIELD_DAILY_QUOTES_CATEGORY to QuoteCategory.fromId(dailyQuotesCategory).id,
        SyncPaths.FIELD_SAVED_QUOTE_IDS to sanitizeQuoteIds(savedQuoteIds).toList().sorted(),
        SyncPaths.FIELD_UPDATED_AT to updatedAtMs
    )

    companion object {
        fun sanitizeQuoteIds(ids: Iterable<String>): Set<String> =
            ids.asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(500)
                .toSet()

        fun sanitizeSuitcase(packages: Iterable<String>): Set<String> {
            val safe = packages.asSequence()
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && !AllowedAppsPolicy.isForbiddenTamperPackage(it) }
                .asIterable()
            return AllowedAppsPolicy.limitSelection(safe)
        }

        fun fromMap(
            data: Map<String, Any?>,
            fallback: BackupPreferencesPayload = BackupPreferencesPayload()
        ): BackupPreferencesPayload {
            val rawDim = (data[SyncPaths.FIELD_OVERLAY_DIM_ALPHA] as? Number)?.toFloat()
            val safeDim = if (rawDim != null && rawDim.isFinite()) {
                rawDim.coerceIn(0.10f, 0.95f)
            } else {
                fallback.overlayDimAlpha
            }
            val rawCountdown = (data[SyncPaths.FIELD_BLOCK_COUNTDOWN_SECONDS] as? Number)?.toInt()
                ?: fallback.blockCountdownSeconds
            val rawBreath = (data[SyncPaths.FIELD_MINDFUL_BREATH_SECONDS] as? Number)?.toInt()
                ?: fallback.mindfulBreathSeconds
            val rawSuitcase = (data[SyncPaths.FIELD_SESSION_SUITCASE_PACKAGES] as? List<*>)
                ?.filterIsInstance<String>()
                ?.let { sanitizeSuitcase(it) }
                ?: fallback.sessionSuitcasePackages
            val rawSavedQuotes = (data[SyncPaths.FIELD_SAVED_QUOTE_IDS] as? List<*>)
                ?.filterIsInstance<String>()
                ?.let { sanitizeQuoteIds(it) }
                ?: fallback.savedQuoteIds

            return BackupPreferencesPayload(
                shortsReelsEnabled =
                    data[SyncPaths.FIELD_SHORTS_REELS_BLOCK_ENABLED] as? Boolean ?: fallback.shortsReelsEnabled,
                instagramReelsEnabled =
                    data[SyncPaths.FIELD_INSTAGRAM_REELS_BLOCK_ENABLED] as? Boolean ?: fallback.instagramReelsEnabled,
                facebookReelsEnabled =
                    data[SyncPaths.FIELD_FACEBOOK_REELS_BLOCK_ENABLED] as? Boolean ?: fallback.facebookReelsEnabled,
                youtubeShortsEnabled =
                    data[SyncPaths.FIELD_YOUTUBE_SHORTS_BLOCK_ENABLED] as? Boolean ?: fallback.youtubeShortsEnabled,
                incognitoBlockEnabled =
                    data[SyncPaths.FIELD_INCOGNITO_BLOCK_ENABLED] as? Boolean ?: fallback.incognitoBlockEnabled,
                blockUnsupportedBrowsersEnabled =
                    data[SyncPaths.FIELD_BLOCK_UNSUPPORTED_BROWSERS_ENABLED] as? Boolean
                        ?: fallback.blockUnsupportedBrowsersEnabled,
                adultContentBlockEnabled =
                    data[SyncPaths.FIELD_ADULT_CONTENT_BLOCK_ENABLED] as? Boolean
                        ?: fallback.adultContentBlockEnabled,
                showExactMatchedWord =
                    data[SyncPaths.FIELD_SHOW_EXACT_MATCHED_WORD] as? Boolean ?: fallback.showExactMatchedWord,
                autoBlockNewApps =
                    data[SyncPaths.FIELD_AUTO_BLOCK_NEW_APPS] as? Boolean ?: fallback.autoBlockNewApps,
                overlayPresetId =
                    ((data[SyncPaths.FIELD_OVERLAY_PRESET_ID] as? Number)?.toInt() ?: fallback.overlayPresetId)
                        .coerceAtLeast(0),
                overlayDimAlpha = safeDim,
                customBlockMessage =
                    ((data[SyncPaths.FIELD_CUSTOM_BLOCK_MESSAGE] as? String) ?: fallback.customBlockMessage)
                        .trim()
                        .take(120),
                showBlockMessage =
                    data[SyncPaths.FIELD_SHOW_BLOCK_MESSAGE] as? Boolean ?: fallback.showBlockMessage,
                showBlockDetails =
                    data[SyncPaths.FIELD_SHOW_BLOCK_DETAILS] as? Boolean ?: fallback.showBlockDetails,
                blockCountdownSeconds = rawCountdown.coerceIn(3, 30),
                themeMode = (data[SyncPaths.FIELD_THEME_MODE] as? String)
                    ?.let { ThemeMode.fromStorageKey(it) }
                    ?: fallback.themeMode,
                dialHapticsEnabled =
                    data[SyncPaths.FIELD_DIAL_HAPTICS_ENABLED] as? Boolean ?: fallback.dialHapticsEnabled,
                dialSoundEnabled =
                    data[SyncPaths.FIELD_DIAL_SOUND_ENABLED] as? Boolean ?: fallback.dialSoundEnabled,
                mindfulBreathSeconds = MindfulTimingPolicy.coerceBreathSeconds(rawBreath),
                sessionSuitcasePackages = rawSuitcase,
                dailyQuotesEnabled =
                    data[SyncPaths.FIELD_DAILY_QUOTES_ENABLED] as? Boolean ?: fallback.dailyQuotesEnabled,
                dailyQuotesCategory = (data[SyncPaths.FIELD_DAILY_QUOTES_CATEGORY] as? String)
                    ?.let { QuoteCategory.fromId(it).id }
                    ?: fallback.dailyQuotesCategory,
                savedQuoteIds = rawSavedQuotes
            )
        }

        fun mergeForRestore(
            local: BackupPreferencesPayload,
            cloud: BackupPreferencesPayload,
            isChallengeActive: Boolean
        ): BackupPreferencesPayload {
            val unionSavedQuotes = sanitizeQuoteIds(local.savedQuoteIds + cloud.savedQuoteIds)
            if (!isChallengeActive) return cloud.copy(savedQuoteIds = unionSavedQuotes)
            return cloud.copy(
                shortsReelsEnabled = local.shortsReelsEnabled || cloud.shortsReelsEnabled,
                instagramReelsEnabled = local.instagramReelsEnabled || cloud.instagramReelsEnabled,
                facebookReelsEnabled = local.facebookReelsEnabled || cloud.facebookReelsEnabled,
                youtubeShortsEnabled = local.youtubeShortsEnabled || cloud.youtubeShortsEnabled,
                incognitoBlockEnabled = local.incognitoBlockEnabled || cloud.incognitoBlockEnabled,
                blockUnsupportedBrowsersEnabled =
                    local.blockUnsupportedBrowsersEnabled || cloud.blockUnsupportedBrowsersEnabled,
                adultContentBlockEnabled = local.adultContentBlockEnabled || cloud.adultContentBlockEnabled,
                autoBlockNewApps = local.autoBlockNewApps || cloud.autoBlockNewApps,
                showBlockMessage = local.showBlockMessage || cloud.showBlockMessage,
                blockCountdownSeconds = maxOf(local.blockCountdownSeconds, cloud.blockCountdownSeconds),
                mindfulBreathSeconds = maxOf(local.mindfulBreathSeconds, cloud.mindfulBreathSeconds),
                savedQuoteIds = unionSavedQuotes
            )
        }
    }
}

internal data class BackupStatsPayload(
    val totalFocusSessionsCompleted: Int = 0,
    val totalFocusMinutesCompleted: Long = 0L
) {
    fun toMap(updatedAtMs: Long = System.currentTimeMillis()): Map<String, Any> = hashMapOf(
        SyncPaths.FIELD_TOTAL_FOCUS_SESSIONS_COMPLETED to totalFocusSessionsCompleted.coerceAtLeast(0),
        SyncPaths.FIELD_TOTAL_FOCUS_MINUTES_COMPLETED to totalFocusMinutesCompleted.coerceAtLeast(0L),
        SyncPaths.FIELD_UPDATED_AT to updatedAtMs
    )

    companion object {
        fun fromMap(data: Map<String, Any?>): BackupStatsPayload = BackupStatsPayload(
            totalFocusSessionsCompleted =
                ((data[SyncPaths.FIELD_TOTAL_FOCUS_SESSIONS_COMPLETED] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            totalFocusMinutesCompleted =
                ((data[SyncPaths.FIELD_TOTAL_FOCUS_MINUTES_COMPLETED] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
        )

        fun merge(local: BackupStatsPayload, cloud: BackupStatsPayload): BackupStatsPayload =
            BackupStatsPayload(
                totalFocusSessionsCompleted = maxOf(
                    local.totalFocusSessionsCompleted.coerceAtLeast(0),
                    cloud.totalFocusSessionsCompleted.coerceAtLeast(0)
                ),
                totalFocusMinutesCompleted = maxOf(
                    local.totalFocusMinutesCompleted.coerceAtLeast(0L),
                    cloud.totalFocusMinutesCompleted.coerceAtLeast(0L)
                )
            )
    }
}
