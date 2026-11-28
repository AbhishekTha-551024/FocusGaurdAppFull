package com.focusguard.app.observer

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.core.database.entity.EventType
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.receiver.FocusGuardDeviceAdminReceiver
import com.focusguard.app.service.FocusGuardAccessibilityService
import com.focusguard.app.utils.AccessibilityStatusChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "AccessibilityObserver"

/**
 * Observes [Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES] to arm the transient OEM security-scan
 * suppression window (preventing anti-tapjacking watchdogs on global actions) and log confirmed
 * accessibility deactivations.
 */
class AccessibilityStateObserver(
    private val context: Context,
    private val repository: FocusGuardRepository,
    private val scope: CoroutineScope
) : ContentObserver(Handler(Looper.getMainLooper())) {

    private var verificationJob: Job? = null

    override fun onChange(selfChange: Boolean, uri: Uri?) {
        super.onChange(selfChange, uri)

        val isStillEnabled = AccessibilityStatusChecker.isAccessibilityActive(context)

        if (!isStillEnabled) {
            // Some OEM security managers transiently blank ENABLED_ACCESSIBILITY_SERVICES for 2-5s
            // when Settings opens. Arm the suppression window immediately so global actions do not
            // trip an OEM anti-tapjacking watchdog.
            FocusGuardAccessibilityService.markOemScanActive(windowMs = Timings.A11Y_OBSERVER_COOLDOWN_MS)
            Log.d(TAG, "ContentObserver: OEM scan window armed.")

            if (verificationJob == null || verificationJob?.isActive == false) {
                verificationJob = scope.launch(Dispatchers.IO) {
                    delay(1200L)
                    val stillOff = !AccessibilityStatusChecker.isAccessibilityActive(context)
                    if (stillOff) {
                        val isProtected =
                            repository.isFastUninstallProtectionEnabled() &&
                                FocusGuardDeviceAdminReceiver.isDeviceAdminActive(context)
                        if (isProtected && repository.isOnboardingComplete.first()) {
                            repository.logEvent(
                                EventType.ADMIN_DISABLED,
                                "Accessibility Service disabled while protection enabled [ContentObserver]"
                            )
                        }
                    } else {
                        Log.i(TAG, "ContentObserver: Accessibility Service restored within transient OEM scan window.")
                    }
                }
            }
        } else {
            verificationJob?.cancel()
            verificationJob = null
        }
    }

    fun register() {
        try {
            val uri = Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            context.contentResolver.registerContentObserver(uri, false, this)
            Log.i(TAG, "AccessibilityStateObserver registered successfully.")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register AccessibilityStateObserver", e)
        }
    }

    fun unregister() {
        try {
            verificationJob?.cancel()
            verificationJob = null
            context.contentResolver.unregisterContentObserver(this)
            Log.i(TAG, "AccessibilityStateObserver unregistered.")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unregister AccessibilityStateObserver", e)
        }
    }
}
