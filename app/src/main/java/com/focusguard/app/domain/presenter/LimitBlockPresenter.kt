package com.focusguard.app.domain.presenter

import com.focusguard.app.R
import com.focusguard.app.domain.model.*
import java.util.Locale

internal object LimitBlockPresenter {

    fun presentHardBlockedApp(reason: BlockReason.HardBlockedApp, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        return BlockOverlayModel(
            severity = BlockSeverity.LIMIT,
            categoryLabel = LocalizedText(R.string.block_category_app_blocker),
            title = LocalizedText(R.string.block_title_hard_blocked, listOf(appName)),
            summary = LocalizedText(
                if (reason.inSplitScreen) R.string.block_summary_hard_blocked_split
                else R.string.block_summary_hard_blocked,
                listOf(appName)
            ),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_app_blocker),
                triggeredBy = LocalizedText(
                    if (reason.inSplitScreen) R.string.block_trigger_split_screen
                    else R.string.block_trigger_app_surface,
                    listOf(appName)
                ),
                settingName = LocalizedText(R.string.block_setting_app_blocker)
            ),
            nextStep = LocalizedText(R.string.block_next_choose_another_app),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentTimeLimit(
        reason: BlockReason.TimeLimitReached,
        locale: Locale,
        detail: BlockReasonDetailBuilder
    ): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        val resetFormatted = detail.formatEpochTime(reason.resetsAtEpochMs, locale)
        val used = reason.usedMinutes ?: reason.limitMinutes
        val summary = if (reason.inSplitScreen) {
            LocalizedText(R.string.block_summary_time_limit_split, listOf(appName, reason.limitMinutes))
        } else {
            LocalizedText(R.string.block_summary_time_limit, listOf(appName, used, reason.limitMinutes))
        }
        return BlockOverlayModel(
            severity = BlockSeverity.LIMIT,
            categoryLabel = LocalizedText(R.string.block_category_time_limit),
            title = LocalizedText(R.string.block_title_time_limit, listOf(appName)),
            summary = summary,
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_time_limit, listOf(reason.limitMinutes)),
                triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_time_limits),
                extraLines = listOf(
                    BlockDetailLine(
                        LocalizedText(R.string.block_detail_label_resets_at),
                        LocalizedText(R.string.block_value_plain_text, listOf(resetFormatted))
                    )
                )
            ),
            nextStep = LocalizedText(R.string.block_next_available_at, listOf(resetFormatted)),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentSchedule(
        reason: BlockReason.ScheduleBlock,
        locale: Locale,
        detail: BlockReasonDetailBuilder
    ): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        val endsFormatted = detail.formatLocalTime(reason.endsAtHour24, reason.endsAtMinute, locale)
        return BlockOverlayModel(
            severity = BlockSeverity.LIMIT,
            categoryLabel = LocalizedText(R.string.block_category_schedule),
            title = LocalizedText(R.string.block_title_schedule, listOf(reason.scheduleName)),
            summary = LocalizedText(R.string.block_summary_schedule, listOf(appName, reason.scheduleName, endsFormatted)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_schedule, listOf(reason.scheduleName)),
                triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_schedules),
                extraLines = listOf(
                    BlockDetailLine(
                        LocalizedText(R.string.block_detail_label_ends_at),
                        LocalizedText(R.string.block_value_plain_text, listOf(endsFormatted))
                    )
                )
            ),
            nextStep = LocalizedText(R.string.block_next_available_at, listOf(endsFormatted)),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentDeepFocus(reason: BlockReason.DeepFocusOrLockdown, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        val timeText = reason.remainingMillis?.let { detail.formatDuration(it) }
        val hint = reason.allowedAppsHint?.takeIf { it.isNotBlank() }
        val extra = buildList {
            if (timeText != null) add(BlockDetailLine(LocalizedText(R.string.block_detail_label_time_left), timeText))
            if (hint != null) add(BlockDetailLine(LocalizedText(R.string.block_detail_label_allowed_apps), LocalizedText(R.string.block_value_plain_text, listOf(hint))))
        }
        return BlockOverlayModel(
            severity = BlockSeverity.LOCKDOWN,
            categoryLabel = LocalizedText(R.string.block_category_deep_focus),
            title = LocalizedText(R.string.block_title_deep_focus),
            summary = LocalizedText(if (reason.inSplitScreen) R.string.block_summary_deep_focus_split else R.string.block_summary_deep_focus, listOf(appName)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_deep_focus),
                triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_deep_focus),
                extraLines = extra
            ),
            nextStep = if (hint != null) LocalizedText(R.string.block_next_deep_focus_allowed, listOf(hint)) else LocalizedText(R.string.block_next_deep_focus_return),
            primaryAction = BlockPrimaryAction.LEAVE_APP
        )
    }

    fun presentMindfulPause(reason: BlockReason.MindfulPause, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        return BlockOverlayModel(
            severity = BlockSeverity.LIMIT,
            categoryLabel = LocalizedText(R.string.block_category_mindful_pause),
            title = LocalizedText(R.string.block_title_mindful_pause, listOf(appName)),
            summary = LocalizedText(R.string.block_summary_mindful_pause, listOf(appName)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_mindful_pause),
                triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_mindful_apps)
            ),
            nextStep = LocalizedText(R.string.block_next_mindful_pause),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentMindfulEnded(reason: BlockReason.MindfulAllowanceEnded, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        return BlockOverlayModel(
            severity = BlockSeverity.LIMIT,
            categoryLabel = LocalizedText(R.string.block_category_mindful_pause),
            title = LocalizedText(R.string.block_title_mindful_ended, listOf(appName)),
            summary = LocalizedText(R.string.block_summary_mindful_ended, listOf(appName, reason.allowanceMinutes)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_mindful_ended, listOf(reason.allowanceMinutes)),
                triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_mindful_apps)
            ),
            nextStep = LocalizedText(R.string.block_next_choose_another_app),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentNewAppInstall(reason: BlockReason.NewAppInstallBlock, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        return BlockOverlayModel(
            severity = BlockSeverity.LIMIT,
            categoryLabel = LocalizedText(R.string.block_category_new_app),
            title = LocalizedText(R.string.block_title_new_app, listOf(appName)),
            summary = LocalizedText(R.string.block_summary_new_app, listOf(appName)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_new_app),
                triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_new_app)
            ),
            nextStep = LocalizedText(R.string.block_next_review_new_app),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentPreview(detail: BlockReasonDetailBuilder): BlockOverlayModel = BlockOverlayModel(
        severity = BlockSeverity.PREVIEW,
        categoryLabel = LocalizedText(R.string.block_category_preview),
        title = LocalizedText(R.string.block_title_preview),
        summary = LocalizedText(R.string.block_summary_preview),
        detailLines = detail.standardDetailLines(
            ruleName = LocalizedText(R.string.block_rule_preview),
            triggeredBy = LocalizedText(R.string.block_trigger_preview),
            settingName = LocalizedText(R.string.block_setting_overlay_style)
        ),
        nextStep = LocalizedText(R.string.block_next_preview),
        primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
    )
}
