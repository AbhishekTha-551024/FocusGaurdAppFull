package com.focusguard.app.domain.presenter

import com.focusguard.app.R
import com.focusguard.app.domain.model.*

internal object ContentBlockPresenter {

    fun presentKeyword(
        reason: BlockReason.KeywordDetected,
        showExact: Boolean,
        detail: BlockReasonDetailBuilder
    ): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        val surfaceRes = detail.surfaceLabel(reason.surface)
        return when (reason.matchSource) {
            KeywordMatchSource.USER_KEYWORD -> {
                val word = reason.matchedDisplay?.trim().orEmpty().ifBlank { "***" }
                BlockOverlayModel(
                    severity = BlockSeverity.CONTENT,
                    categoryLabel = LocalizedText(R.string.block_category_keyword),
                    title = LocalizedText(R.string.block_title_keyword_user),
                    summary = LocalizedText(R.string.block_summary_keyword_user, listOf(word, appName)),
                    detailLines = detail.standardDetailLines(
                        ruleName = LocalizedText(R.string.block_rule_user_keyword, listOf(word)),
                        triggeredBy = LocalizedText(R.string.block_trigger_app_and_surface, listOf(appName)),
                        settingName = LocalizedText(R.string.block_setting_keyword_blocker),
                        extraLines = listOf(
                            BlockDetailLine(LocalizedText(R.string.block_detail_label_surface), LocalizedText(surfaceRes))
                        )
                    ),
                    primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
                )
            }
            KeywordMatchSource.BUILT_IN_ADULT_PROFILE -> {
                val catRes = detail.adultRuleCategoryLabel(reason.ruleCode)
                val maskedOrExact = detail.maskDisplayTerm(reason.matchedDisplay, showExact, isDomain = false)
                val summary = if (maskedOrExact != null) {
                    LocalizedText(R.string.block_summary_adult_keyword_with_term, listOf(appName, maskedOrExact))
                } else {
                    LocalizedText(R.string.block_summary_adult_keyword_no_term, listOf(appName))
                }
                BlockOverlayModel(
                    severity = BlockSeverity.CONTENT,
                    categoryLabel = LocalizedText(R.string.block_category_adult_content),
                    title = LocalizedText(R.string.block_title_adult_keyword),
                    summary = summary,
                    detailLines = detail.standardDetailLines(
                        ruleName = LocalizedText(catRes),
                        triggeredBy = LocalizedText(R.string.block_trigger_app_and_surface, listOf(appName)),
                        settingName = LocalizedText(R.string.block_setting_adult_shield),
                        extraLines = listOf(
                            BlockDetailLine(LocalizedText(R.string.block_detail_label_surface), LocalizedText(surfaceRes))
                        )
                    ),
                    primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
                )
            }
        }
    }

    fun presentAdultSite(
        reason: BlockReason.AdultSite,
        showExact: Boolean,
        detail: BlockReasonDetailBuilder
    ): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        val surfaceRes = detail.surfaceLabel(reason.surface)
        val catRes = detail.adultCategoryLabel(reason.category)
        val maskedOrExact = detail.maskDisplayTerm(reason.matchedHostDisplay, showExact, isDomain = true)
        val summary = if (maskedOrExact != null) {
            LocalizedText(R.string.block_summary_adult_site_with_host, listOf(appName, maskedOrExact))
        } else {
            LocalizedText(R.string.block_summary_adult_site_no_host, listOf(appName))
        }
        return BlockOverlayModel(
            severity = BlockSeverity.CONTENT,
            categoryLabel = LocalizedText(R.string.block_category_adult_content),
            title = LocalizedText(R.string.block_title_adult_site),
            summary = summary,
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(catRes),
                triggeredBy = LocalizedText(R.string.block_trigger_app_and_surface, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_adult_shield),
                extraLines = listOf(
                    BlockDetailLine(LocalizedText(R.string.block_detail_label_surface), LocalizedText(surfaceRes))
                )
            ),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentUnsupportedBrowser(
        reason: BlockReason.UnsupportedBrowser,
        detail: BlockReasonDetailBuilder
    ): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        return BlockOverlayModel(
            severity = BlockSeverity.CONTENT,
            categoryLabel = LocalizedText(R.string.block_category_unsupported_browser),
            title = LocalizedText(R.string.block_title_unsupported_browser, listOf(appName)),
            summary = LocalizedText(R.string.block_summary_unsupported_browser, listOf(appName, reason.supportedBrowsersSummary)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_unsupported_browser),
                triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_unsupported_browsers)
            ),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentIncognito(
        reason: BlockReason.IncognitoBlocked,
        detail: BlockReasonDetailBuilder
    ): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        return BlockOverlayModel(
            severity = BlockSeverity.CONTENT,
            categoryLabel = LocalizedText(R.string.block_category_incognito),
            title = LocalizedText(R.string.block_title_incognito),
            summary = LocalizedText(R.string.block_summary_incognito, listOf(appName)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_incognito),
                triggeredBy = LocalizedText(R.string.block_trigger_incognito_tab, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_incognito)
            ),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentReelsOrShorts(
        reason: BlockReason.ReelsOrShortsBlocked,
        detail: BlockReasonDetailBuilder
    ): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        val platformRes = detail.platformLabel(reason.platform)
        val shortSurfaceRes = detail.shortSurfaceLabel(reason.surface)
        val titleRes = when (reason.platform) {
            ShortVideoPlatform.YOUTUBE_SHORTS -> R.string.block_title_shorts
            ShortVideoPlatform.INSTAGRAM_REELS -> R.string.block_title_instagram_reels
            ShortVideoPlatform.FACEBOOK_REELS -> R.string.block_title_facebook_reels
            else -> R.string.block_title_short_video
        }
        val settingRes = when (reason.platform) {
            ShortVideoPlatform.YOUTUBE_SHORTS -> R.string.block_setting_youtube_shorts
            ShortVideoPlatform.INSTAGRAM_REELS -> R.string.block_setting_instagram_reels
            ShortVideoPlatform.FACEBOOK_REELS -> R.string.block_setting_facebook_reels
            else -> R.string.block_setting_shorts_reels
        }
        return BlockOverlayModel(
            severity = BlockSeverity.CONTENT,
            categoryLabel = LocalizedText(platformRes),
            title = LocalizedText(titleRes),
            summary = LocalizedText(R.string.block_summary_reels_or_shorts, listOf(appName)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(platformRes),
                triggeredBy = LocalizedText(R.string.block_trigger_app_and_surface, listOf(appName)),
                settingName = LocalizedText(settingRes),
                extraLines = listOf(
                    BlockDetailLine(LocalizedText(R.string.block_detail_label_surface), LocalizedText(shortSurfaceRes))
                )
            ),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }
}
