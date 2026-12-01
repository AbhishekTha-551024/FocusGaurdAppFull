package com.focusguard.app.service.runtime

import android.content.Intent
import android.widget.Toast
import com.focusguard.app.R
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.service.FocusGuardAccessibilityService

internal class SecurityTamperDelegate(
    private val service: FocusGuardAccessibilityService,
    private val runtime: ServiceRuntime
) {
    fun handleSecurityTamper(
        reason: BlockReason,
        toastMessage: String? = null
    ) {
        val resolvedToast = toastMessage ?: defaultToastFor(reason)
        runtime.deps.tamperResponseHandler.handleSecurityTamper(
            reason = reason,
            toastMessage = resolvedToast,
            isOemScanWindowActive = { service.isOemScanWindowActive() },
            onUpdateLastBlockTimestamp = { runtime.timestamps.lastBlockTimestamp = it },
            triggerBlockHaptic = { runtime.windowActions.triggerBlockHaptic() },
            showHudToast = { msg ->
                runtime.mainHandler.post {
                    Toast.makeText(service.applicationContext, msg, Toast.LENGTH_LONG).show()
                }
            },
            sendGlobalAction = { service.sendGlobalAction(it) },
            launchHomeIntent = {
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                }
                service.startActivity(homeIntent)
            },
            postDelayed = { delayMs, action -> runtime.mainHandler.postDelayed(action, delayMs) },
            onTriggerBlockWithHomeAlreadySent = { blockReason ->
                runtime.blockTrigger.triggerBlockWithHomeAlreadySent(blockReason)
            },
            scope = runtime.scope
        )
    }

    private fun defaultToastFor(reason: BlockReason): String = when (reason) {
        is BlockReason.AccessibilityDisableAttempt -> service.getString(R.string.accessibility_protection_toast)
        is BlockReason.DeviceAdminDeactivation -> service.getString(R.string.device_admin_protection_toast)
        is BlockReason.SettingsTamper.HideAppsBlocked -> service.getString(R.string.toast_hide_apps_protected)
        is BlockReason.SettingsTamper.DateTimeSettingsBlocked -> service.getString(R.string.toast_date_time_protected)
        is BlockReason.SettingsTamper.BatteryRestrictionBlocked -> service.getString(R.string.toast_battery_restriction_protected)
        is BlockReason.AntiCloner -> service.getString(R.string.toast_cloner_protected)
        is BlockReason.UninstallProtection.SettingsForceStopOrClearData -> service.getString(R.string.toast_app_info_protected)
        else -> service.getString(R.string.toast_uninstall_protected)
    }
}
