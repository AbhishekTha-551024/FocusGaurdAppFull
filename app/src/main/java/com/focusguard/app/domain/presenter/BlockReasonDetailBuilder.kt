package com.focusguard.app.domain.presenter

import com.focusguard.app.R
import com.focusguard.app.domain.model.*
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal class BlockReasonDetailBuilder(
    private val clock: Clock
) {
    fun surfaceLabel(surface: MatchSurface): Int = when (surface) {
        MatchSurface.SEARCH_FIELD -> R.string.block_surface_search_field
        MatchSurface.URL_BAR -> R.string.block_surface_url_bar
        MatchSurface.PAGE_TEXT -> R.string.block_surface_page_text
        MatchSurface.PAGE_TITLE -> R.string.block_surface_page_title
        MatchSurface.AUTOCOMPLETE -> R.string.block_surface_autocomplete
    }

    fun platformLabel(platform: ShortVideoPlatform): Int = when (platform) {
        ShortVideoPlatform.YOUTUBE_SHORTS -> R.string.block_platform_youtube_shorts
        ShortVideoPlatform.INSTAGRAM_REELS -> R.string.block_platform_instagram_reels
        ShortVideoPlatform.FACEBOOK_REELS -> R.string.block_platform_facebook_reels
        ShortVideoPlatform.SNAPCHAT_SPOTLIGHT -> R.string.block_platform_snapchat_spotlight
        ShortVideoPlatform.TIKTOK -> R.string.block_platform_tiktok
        ShortVideoPlatform.REDDIT_SHORT_VIDEO -> R.string.block_platform_reddit_short_video
    }

    fun shortSurfaceLabel(surface: ShortVideoSurface): Int = when (surface) {
        ShortVideoSurface.REELS_TAB -> R.string.block_short_surface_reels_tab
        ShortVideoSurface.SHORTS_TAB -> R.string.block_short_surface_shorts_tab
        ShortVideoSurface.PLAYER_FEED -> R.string.block_short_surface_player_feed
        ShortVideoSurface.SHARED_LINK_OR_PLAYER -> R.string.block_short_surface_shared_or_player
        ShortVideoSurface.UNKNOWN -> R.string.block_short_surface_unknown
    }

    fun adultCategoryLabel(category: AdultSiteCategory): Int = when (category) {
        AdultSiteCategory.ADULT_DOMAIN -> R.string.block_adult_cat_domain
        AdultSiteCategory.ADULT_TLD -> R.string.block_adult_cat_tld
        AdultSiteCategory.DEBUG_TEST_DOMAIN -> R.string.block_adult_cat_test_domain
    }

    fun adultRuleCategoryLabel(ruleCode: String?): Int = when (ruleCode) {
        "DEBUG_TEST_TOKEN" -> R.string.block_adult_cat_test_token
        "RULE_OBFUSCATED_SPACED", "RULE_SPACED" -> R.string.block_adult_cat_spaced_obfuscated
        "RULE_LEET_TOKEN", "RULE_STRETCHED_TOKEN" -> R.string.block_adult_cat_obfuscated
        "RULE_COLLAPSED_QUERY", "RULE_BIGRAM" -> R.string.block_adult_cat_phrase
        else -> R.string.block_adult_cat_search_term
    }

    fun clonerSourceLabel(source: ClonerDetectionSource): Int = when (source) {
        ClonerDetectionSource.CLONER_PACKAGE -> R.string.block_cloner_source_package
        ClonerDetectionSource.CLONED_APP_VIEW -> R.string.block_cloner_source_cloned_view
        ClonerDetectionSource.SETTINGS_DUAL_APPS -> R.string.block_cloner_source_dual_apps
        ClonerDetectionSource.SPLIT_SCREEN -> R.string.block_cloner_source_split_screen
    }

    fun formatLocalTime(hour24: Int, minute: Int, locale: Locale): String {
        val localTime = LocalTime.of(hour24.coerceIn(0, 23), minute.coerceIn(0, 59))
        return DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .withLocale(locale)
            .format(localTime)
    }

    fun formatEpochTime(epochMs: Long, locale: Locale): String {
        val targetInstant = if (epochMs > 0L) {
            Instant.ofEpochMilli(epochMs)
        } else {
            nextMidnightInstant()
        }
        val zdt = ZonedDateTime.ofInstant(targetInstant, clock.zone)
        return DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .withLocale(locale)
            .format(zdt.toLocalTime())
    }

    fun nextMidnightInstant(): Instant =
        ZonedDateTime.now(clock)
            .toLocalDate()
            .plusDays(1)
            .atStartOfDay(clock.zone)
            .toInstant()

    fun formatDuration(remainingMillis: Long): LocalizedText {
        val totalSeconds = (remainingMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> LocalizedText(R.string.block_duration_hours_minutes, listOf(hours, minutes))
            minutes > 0L -> LocalizedText(R.string.block_duration_minutes, listOf(minutes))
            else -> LocalizedText(R.string.block_duration_seconds, listOf(seconds.coerceAtLeast(1L)))
        }
    }

    fun standardDetailLines(
        ruleName: LocalizedText,
        triggeredBy: LocalizedText,
        settingName: LocalizedText,
        extraLines: List<BlockDetailLine> = emptyList()
    ): List<BlockDetailLine> = buildList {
        add(BlockDetailLine(LocalizedText(R.string.block_detail_label_rule), ruleName))
        add(BlockDetailLine(LocalizedText(R.string.block_detail_label_triggered_by), triggeredBy))
        addAll(extraLines)
        add(BlockDetailLine(LocalizedText(R.string.block_detail_label_setting), settingName))
    }

    fun maskDisplayTerm(raw: String?, showExact: Boolean, isDomain: Boolean): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return null
        if (showExact) return clean
        return if (isDomain) MaskingUtils.maskDomainOrRule(clean) else MaskingUtils.maskMatchedWord(clean)
    }
}
