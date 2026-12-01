package com.focusguard.app.domain.presenter

import com.focusguard.app.R
import com.focusguard.app.domain.model.*

internal object ProtectionBlockPresenter {

    fun presentUninstall(reason: BlockReason.UninstallProtection, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        val (title, summary, triggeredBy) = when (reason) {
            is BlockReason.UninstallProtection.LauncherLongPressPopup -> when (reason.action) {
                LauncherPopupAction.CLONE_SHORTCUT -> Triple(
                    LocalizedText(R.string.block_title_uninstall_clone_shortcut),
                    LocalizedText(R.string.block_summary_uninstall_clone_shortcut, listOf(appName)),
                    LocalizedText(R.string.block_trigger_launcher_clone_shortcut, listOf(appName))
                )
                LauncherPopupAction.UNINSTALL_SHORTCUT -> Triple(
                    LocalizedText(R.string.block_title_uninstall_launcher_shortcut),
                    LocalizedText(R.string.block_summary_uninstall_launcher_shortcut, listOf(appName)),
                    LocalizedText(R.string.block_trigger_launcher_uninstall_shortcut, listOf(appName))
                )
                LauncherPopupAction.LONG_PRESS_MENU -> Triple(
                    LocalizedText(R.string.block_title_uninstall_launcher_hold),
                    LocalizedText(R.string.block_summary_uninstall_launcher_hold, listOf(appName)),
                    LocalizedText(R.string.block_trigger_launcher_long_press, listOf(appName))
                )
            }
            is BlockReason.UninstallProtection.LauncherDragUninstall -> Triple(
                LocalizedText(R.string.block_title_uninstall_launcher_drag),
                LocalizedText(R.string.block_summary_uninstall_launcher_drag, listOf(appName)),
                LocalizedText(R.string.block_trigger_launcher_drag, listOf(appName))
            )
            is BlockReason.UninstallProtection.AppInfoScreen -> {
                val isDisable = reason.action == AppInfoDestructiveAction.DISABLE
                Triple(
                    LocalizedText(if (isDisable) R.string.block_title_disable_app_info else R.string.block_title_uninstall_app_info),
                    LocalizedText(if (isDisable) R.string.block_summary_disable_app_info else R.string.block_summary_uninstall_app_info, listOf(appName)),
                    LocalizedText(if (isDisable) R.string.block_trigger_app_info_disable else R.string.block_trigger_app_info_uninstall, listOf(appName))
                )
            }
            is BlockReason.UninstallProtection.UninstallDialog -> Triple(
                LocalizedText(R.string.block_title_uninstall_dialog),
                LocalizedText(R.string.block_summary_uninstall_installer, listOf(appName)),
                LocalizedText(R.string.block_trigger_installer_dialog, listOf(appName))
            )
            is BlockReason.UninstallProtection.SettingsForceStopOrClearData -> {
                val isClear = reason.action == ForceStopOrClearAction.CLEAR_DATA
                Triple(
                    LocalizedText(if (isClear) R.string.block_title_settings_clear_data else R.string.block_title_settings_force_stop),
                    LocalizedText(if (isClear) R.string.block_summary_settings_clear_data else R.string.block_summary_settings_force_stop, listOf(appName)),
                    LocalizedText(if (isClear) R.string.block_trigger_clear_data else R.string.block_trigger_force_stop, listOf(appName))
                )
            }
        }
        return BlockOverlayModel(
            severity = BlockSeverity.PROTECTION,
            categoryLabel = LocalizedText(R.string.block_category_uninstall_protection),
            title = title,
            summary = summary,
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_uninstall_protection),
                triggeredBy = triggeredBy,
                settingName = LocalizedText(R.string.block_setting_uninstall_protection)
            ),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentDeviceAdmin(reason: BlockReason.DeviceAdminDeactivation, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        return BlockOverlayModel(
            severity = BlockSeverity.PROTECTION,
            categoryLabel = LocalizedText(R.string.block_category_device_admin),
            title = LocalizedText(R.string.block_title_device_admin),
            summary = LocalizedText(
                if (reason.deactivateClicked) R.string.block_summary_device_admin_clicked
                else R.string.block_summary_device_admin_screen,
                listOf(appName)
            ),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_device_admin),
                triggeredBy = LocalizedText(R.string.block_trigger_device_admin, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_uninstall_protection)
            ),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentAccessibility(reason: BlockReason.AccessibilityDisableAttempt, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        val isToggle = reason.surface == AccessibilityTamperSurface.TOGGLE_CLICK
        return BlockOverlayModel(
            severity = BlockSeverity.PROTECTION,
            categoryLabel = LocalizedText(R.string.block_category_accessibility_protection),
            title = LocalizedText(if (isToggle) R.string.block_title_a11y_toggle else R.string.block_title_a11y_detail),
            summary = LocalizedText(if (isToggle) R.string.block_summary_a11y_toggle else R.string.block_summary_a11y_detail, listOf(appName)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_accessibility_protection),
                triggeredBy = LocalizedText(if (isToggle) R.string.block_trigger_a11y_toggle else R.string.block_trigger_a11y_detail, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_uninstall_protection)
            ),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }

    fun presentSettingsTamper(reason: BlockReason.SettingsTamper, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        return when (reason) {
            is BlockReason.SettingsTamper.HideAppsBlocked -> BlockOverlayModel(
                severity = BlockSeverity.PROTECTION,
                categoryLabel = LocalizedText(R.string.block_category_settings_protection),
                title = LocalizedText(R.string.block_title_hide_apps),
                summary = LocalizedText(
                    if (reason.inSystemSettings) R.string.block_summary_hide_apps_settings
                    else R.string.block_summary_hide_apps_launcher,
                    listOf(appName)
                ),
                detailLines = detail.standardDetailLines(
                    ruleName = LocalizedText(R.string.block_rule_hide_apps),
                    triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                    settingName = LocalizedText(R.string.block_setting_uninstall_protection)
                ),
                primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
            )
            is BlockReason.SettingsTamper.ClockTamperDetected -> BlockOverlayModel(
                severity = BlockSeverity.PROTECTION,
                categoryLabel = LocalizedText(R.string.block_category_clock_tamper),
                title = LocalizedText(R.string.block_title_clock_tamper),
                summary = LocalizedText(R.string.block_summary_clock_tamper, listOf(appName)),
                detailLines = detail.standardDetailLines(
                    ruleName = LocalizedText(R.string.block_rule_clock_tamper),
                    triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                    settingName = LocalizedText(R.string.block_setting_uninstall_protection)
                ),
                primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
            )
            is BlockReason.SettingsTamper.DateTimeSettingsBlocked -> BlockOverlayModel(
                severity = BlockSeverity.PROTECTION,
                categoryLabel = LocalizedText(R.string.block_category_settings_protection),
                title = LocalizedText(R.string.block_title_date_time_settings),
                summary = LocalizedText(R.string.block_summary_date_time_settings, listOf(appName)),
                detailLines = detail.standardDetailLines(
                    ruleName = LocalizedText(R.string.block_rule_date_time_settings),
                    triggeredBy = LocalizedText(R.string.block_trigger_date_time_settings, listOf(appName)),
                    settingName = LocalizedText(R.string.block_setting_uninstall_protection)
                ),
                primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
            )
            is BlockReason.SettingsTamper.BatteryRestrictionBlocked -> BlockOverlayModel(
                severity = BlockSeverity.PROTECTION,
                categoryLabel = LocalizedText(R.string.block_category_settings_protection),
                title = LocalizedText(R.string.block_title_battery_restriction),
                summary = LocalizedText(R.string.block_summary_battery_restriction, listOf(appName)),
                detailLines = detail.standardDetailLines(
                    ruleName = LocalizedText(R.string.block_rule_battery_restriction),
                    triggeredBy = LocalizedText(R.string.block_trigger_battery_restriction, listOf(appName)),
                    settingName = LocalizedText(R.string.block_setting_uninstall_protection)
                ),
                primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
            )
        }
    }

    fun presentAntiCloner(reason: BlockReason.AntiCloner, detail: BlockReasonDetailBuilder): BlockOverlayModel {
        val appName = reason.sourceApp.labelOrPackage()
        val srcRes = detail.clonerSourceLabel(reason.detectionSource)
        return BlockOverlayModel(
            severity = BlockSeverity.PROTECTION,
            categoryLabel = LocalizedText(R.string.block_category_anti_cloner),
            title = LocalizedText(R.string.block_title_anti_cloner),
            summary = LocalizedText(R.string.block_summary_anti_cloner, listOf(appName)),
            detailLines = detail.standardDetailLines(
                ruleName = LocalizedText(R.string.block_rule_anti_cloner),
                triggeredBy = LocalizedText(R.string.block_trigger_app_surface, listOf(appName)),
                settingName = LocalizedText(R.string.block_setting_anti_cloner),
                extraLines = listOf(
                    BlockDetailLine(LocalizedText(R.string.block_detail_label_detection), LocalizedText(srcRes))
                )
            ),
            primaryAction = BlockPrimaryAction.CLOSE_OVERLAY
        )
    }
}
