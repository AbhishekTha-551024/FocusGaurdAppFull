package com.focusguard.app.utils

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityManager
import com.focusguard.app.core.datastore.DirectBootStorage
import com.focusguard.app.service.FocusGuardAccessibilityService

private const val TAG = "AccessibilityStatus"

/**
 * Read-only status checker for Accessibility Service and related system permissions.
 */
object AccessibilityStatusChecker {

    /** Fully qualified component string as written to ENABLED_ACCESSIBILITY_SERVICES. */
    fun targetComponent(context: Context): String =
        "${context.packageName}/${FocusGuardAccessibilityService::class.java.name}"

    /** Leading-dot component variant some OEM builds keep in the same setting. */
    fun shortComponent(context: Context): String =
        "${context.packageName}/.service.${FocusGuardAccessibilityService::class.java.simpleName}"

    /**
     * True when the OS currently reports FocusGuard's Accessibility Service as enabled.
     */
    fun isAccessibilityActive(context: Context): Boolean =
        isAccessibilityBoundNow(context) || isAccessibilityConfiguredInSettings(context)

    /**
     * True when the service is both bound in-process and listed in Settings.Secure.
     */
    fun isAccessibilityHealthy(context: Context): Boolean =
        FocusGuardAccessibilityService.isServiceRunning && isAccessibilityConfiguredInSettings(context)

    /**
     * Asks AccessibilityManager which of our services the framework currently reports as enabled.
     */
    fun isAccessibilityBoundNow(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE)
            as? AccessibilityManager ?: return false
        if (!am.isEnabled) return false

        val services = try {
            am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        } catch (_: Exception) {
            return false
        }

        return services.any { it.resolveInfo?.serviceInfo?.packageName == context.packageName }
    }

    /** Checks whether the device is currently in Direct Boot mode (before user first unlock). */
    fun isDirectBootLocked(context: Context): Boolean = !DirectBootStorage.isUserUnlocked(context)

    /** Checks whether WRITE_SECURE_SETTINGS permission is granted. */
    fun canWriteSecureSettings(context: Context): Boolean = try {
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) {
        false
    }

    /** Checks whether FocusGuard's Accessibility Service is configured in Secure Settings. */
    fun isAccessibilityConfiguredInSettings(context: Context): Boolean {
        return try {
            val isA11yGloballyEnabled = Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0
            ) == 1
            if (!isA11yGloballyEnabled) return false

            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()

            isComponentEnabledInSetting(
                enabledServices = enabledServices,
                targetComponent = targetComponent(context),
                shortComponent = shortComponent(context)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Error checking isAccessibilityConfiguredInSettings: ${e.message}")
            false
        }
    }

    /** Matches FocusGuard's component strings inside Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES. */
    fun isComponentEnabledInSetting(
        enabledServices: String?,
        targetComponent: String,
        shortComponent: String
    ): Boolean {
        if (enabledServices.isNullOrBlank()) return false
        return enabledServices.split(":").any { item ->
            val trimmed = item.trim()
            trimmed.equals(targetComponent, ignoreCase = true) ||
                trimmed.equals(shortComponent, ignoreCase = true)
        }
    }
}
