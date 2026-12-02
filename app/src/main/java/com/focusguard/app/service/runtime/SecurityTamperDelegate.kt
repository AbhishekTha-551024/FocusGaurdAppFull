package com.focusguard.app.service.runtime

import android.content.Intent
import android.widget.Toast
import com.focusguard.app.R
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.service.FocusGuardAccessibilityService
import com.focusguard.app.service.utils.TamperResponsePolicy
import kotlinx.coroutines.Job

internal class SecurityTamperDelegate(
    private val service: FocusGuardAccessibilityService,
    private val runtime: ServiceRuntime
) {
    @Volatile
    private var pendingTamperJob: Job? = null

    @Volatile
    private var pendingSettingsJob: Job? = null

    fun cancelPending() {
        pendingSettingsJob?.cancel()
        pendingSettingsJob = null
        pendingTamperJob?.cancel()
        pendingTamperJob = null
    }

    fun handleSecurityTamper(
        reason: BlockReason,
        toastMessage: String? = null
    ) {
        val pkg = reason.sourceApp?.packageName.orEmpty()
        val isSettingsPop = TamperResponsePolicy.shouldPopBeforeHome(reason, pkg)
        val resolvedToast = toastMessage ?: defaultToastFor(reason)
        val launched = runtime.deps.tamperResponseHandler.handleSecurityTamper(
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
            onTriggerBlockWithHomeAlreadySent = { blockReason ->
                runtime.blockTrigger.triggerBlockWithHomeAlreadySent(blockReason)
            },
            scope = runtime.scope,
            isTamperInFlight = { pendingSettingsJob?.isActive == true },
            lastTamperElapsed = { runtime.timestamps.lastSecurityTamperElapsed },
            onMarkTamperStarted = { runtime.timestamps.lastSecurityTamperElapsed = it },
            onCancelPendingSettings = {
                pendingSettingsJob?.cancel()
                pendingSettingsJob = null
            }
        )
        if (launched != null) {
            if (pendingTamperJob !== launched) {
                pendingTamperJob?.cancel()
            }
            pendingTamperJob = launched
            launched.invokeOnCompletion {
                if (pendingTamperJob === launched) pendingTamperJob = null
            }
            if (isSettingsPop) {
                pendingSettingsJob = launched
                launched.invokeOnCompletion {
                    if (pendingSettingsJob === launched) pendingSettingsJob = null
                }
            }
        }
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
