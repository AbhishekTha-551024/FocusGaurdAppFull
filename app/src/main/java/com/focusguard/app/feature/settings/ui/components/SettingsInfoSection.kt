package com.focusguard.app.feature.settings.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.settings.domain.NoticeUnreadPolicy

/**
 * Bottom Settings section grouping Notice, FAQ, Send feedback,
 * Copyright infringement report, and About.
 */
@Composable
fun SettingsInfoSection(
    lastReadNoticeVersion: String,
    onOpenNotice: () -> Unit,
    onOpenFaq: () -> Unit,
    onOpenFeedback: () -> Unit,
    onOpenCopyrightReport: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    val hasUnreadNotice = NoticeUnreadPolicy.hasUnread(lastReadNoticeVersion)

    Column(modifier = modifier.fillMaxWidth()) {
        SettingsSectionHeader(title = stringResource(R.string.settings_section_info))
        SettingsGroupCard {
            SettingsActionRow(
                title = stringResource(R.string.settings_row_notice_title),
                subtitle = stringResource(R.string.settings_row_notice_subtitle),
                leadingIcon = FgIcons.Notice,
                leadingTint = c.accent,
                leadingBg = c.accentSoft,
                trailingValue = if (hasUnreadNotice) stringResource(R.string.settings_row_notice_unread_badge) else null,
                showBadgeDot = hasUnreadNotice,
                onClick = onOpenNotice
            )
            SettingsGroupDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_row_faq_title),
                subtitle = stringResource(R.string.settings_row_faq_subtitle),
                leadingIcon = FgIcons.Help,
                leadingTint = c.success,
                leadingBg = c.successSoft,
                onClick = onOpenFaq
            )
            SettingsGroupDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_row_feedback_title),
                subtitle = stringResource(R.string.settings_row_feedback_subtitle),
                leadingIcon = FgIcons.Email,
                leadingTint = c.accent,
                leadingBg = c.accentSoft,
                onClick = onOpenFeedback
            )
            SettingsGroupDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_row_copyright_title),
                subtitle = stringResource(R.string.settings_row_copyright_subtitle),
                leadingIcon = FgIcons.Copyright,
                leadingTint = c.warning,
                leadingBg = c.warningSoft,
                onClick = onOpenCopyrightReport
            )
            SettingsGroupDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_row_about_title),
                subtitle = stringResource(R.string.settings_row_about_subtitle),
                leadingIcon = FgIcons.Info,
                leadingTint = c.textPrimary,
                leadingBg = c.surface2,
                onClick = onOpenAbout
            )
        }
    }
}
