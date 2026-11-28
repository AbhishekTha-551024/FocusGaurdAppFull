package com.focusguard.app.service.handlers

import android.content.ContentResolver
import android.provider.Settings
import android.util.Log
import com.focusguard.app.core.common.constants.OemPackages
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FocusGuardService"

/**
 * Detects OEM security scan windows across device manufacturers where the system may
 * transiently clear ENABLED_ACCESSIBILITY_SERVICES while performing a background scan.
 */
@Singleton
class OemScanDetector @Inject constructor() {

    fun isOemSecurityPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return OemPackages.OEM_SECURITY_PACKAGES.contains(lower)
    }

    fun isAccessibilityTransientlyOff(contentResolver: ContentResolver, ownPackageName: String): Boolean {
        return try {
            val enabledSvcs = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: ""
            !enabledSvcs.contains(ownPackageName)
        } catch (e: Exception) {
            Log.d(TAG, "ENABLED_ACCESSIBILITY_SERVICES query error: ${e.message}")
            false
        }
    }
}

