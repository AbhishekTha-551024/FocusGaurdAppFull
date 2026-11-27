package com.focusguard.app.service.utils

import android.content.Context
import android.provider.Settings
import android.util.Log
import com.focusguard.app.utils.AccessibilityStatusChecker

/**
 * Deliberate removal path used only for an authorized clean uninstall.
 * Removes FocusGuard's component from [Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES] when
 * WRITE_SECURE_SETTINGS is available so a dead entry is not left behind after uninstall.
 */
object AccessibilityServiceDisabler {

    private const val TAG = "FocusGuardService"

    fun removeFromEnabledServices(context: Context, serviceClassName: String) {
        try {
            if (!AccessibilityStatusChecker.canWriteSecureSettings(context)) {
                Log.w(TAG, "Cannot remove accessibility component: WRITE_SECURE_SETTINGS is not granted.")
                return
            }

            val contentResolver = context.contentResolver
            val current = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()

            if (current.isBlank()) {
                Log.d(TAG, "Enabled-services setting is blank; nothing to remove.")
                return
            }

            val targetComponent = "${context.packageName}/$serviceClassName"
            val shortComponent = AccessibilityStatusChecker.shortComponent(context)
            if (!AccessibilityStatusChecker.isComponentEnabledInSetting(
                    current,
                    targetComponent,
                    shortComponent
                )
            ) {
                Log.d(TAG, "FocusGuard is not listed in enabled accessibility services; nothing to remove.")
                return
            }

            val updated = removeComponent(
                currentServices = current,
                targetComponent = targetComponent,
                shortComponent = shortComponent
            )
            Settings.Secure.putString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                updated
            )

            if (updated.isEmpty()) {
                Settings.Secure.putString(
                    contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    "0"
                )
            }
            Log.i(TAG, "Removed FocusGuard from ENABLED_ACCESSIBILITY_SERVICES programmatically")
        } catch (e: Exception) {
            Log.w(TAG, "Could not remove from Secure.Settings: ${e.message}")
        }
    }

    internal fun removeComponent(
        currentServices: String,
        targetComponent: String,
        shortComponent: String
    ): String = currentServices
        .split(":")
        .map { it.trim() }
        .filter {
            it.isNotEmpty() &&
                !it.equals(targetComponent, ignoreCase = true) &&
                !it.equals(shortComponent, ignoreCase = true)
        }
        .joinToString(":")
}
