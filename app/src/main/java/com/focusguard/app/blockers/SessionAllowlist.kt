package com.focusguard.app.blockers

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.Telephony
import android.telecom.TelecomManager
import android.util.Log
import com.focusguard.app.domain.policy.CallSurfacePolicy

/**
 * SessionAllowlist:
 * Shared package classification for Deep Focus and regular blockers.
 *
 * Extracted from SessionBlockManager to keep that file under the 300-line limit.
 */
object SessionAllowlist {
    private const val TAG = "SessionBlockManager"

    data class SystemCallPackages(
        val defaultDialerPackage: String?,
        val defaultSmsPackage: String?,
        val defaultAlarmPackages: Set<String> = emptySet(),
        val defaultImePackage: String? = null
    )

    private val OEM_CLOCK_PACKAGES = setOf(
        "com.android.bbkclock",
        "com.vivo.clock",
        "com.coloros.alarmclock",
        "com.oneplus.deskclock",
        "com.sec.android.app.clockpackage",
        "com.miui.clock",
        "com.huawei.deskclock"
    )

    /**
     * Pure call-surface check (no context, no IPC) used on the accessibility hot path.
     *
     * Deliberately narrow: dialer / in-call UI / telephony / caller-ID only. It must NOT
     * use the broad contains("phone") / clock / alarm rules from the Deep Focus allowlist,
     * because those silent exemptions caused user-blocklisted apps to never block.
     */
    internal fun isCallSurfaceName(pkg: String): Boolean {
        return CallSurfacePolicy.isNamedCallSurface(pkg)
    }

    fun isKnownVoipCallPackage(pkg: String): Boolean =
        CallSurfacePolicy.isKnownVoipCallPackage(pkg)

    fun resolveSystemCallPackages(context: Context): SystemCallPackages {
        val defaultDialer = try {
            (context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)
                ?.defaultDialerPackage
                ?.lowercase()
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to resolve the default dialer", e)
            null
        }
        val defaultSms = try {
            Telephony.Sms.getDefaultSmsPackage(context)?.lowercase()
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to resolve the default SMS app", e)
            null
        }
        val alarmPackages = resolveAlarmPackages(context)
        val imePackage = EssentialAppsResolver.resolveActiveImePackage(context)
        return SystemCallPackages(defaultDialer, defaultSms, alarmPackages, imePackage)
    }

    private fun resolveAlarmPackages(context: Context): Set<String> {
        val pm = context.packageManager ?: return emptySet()
        val found = mutableSetOf<String>()
        val actions = listOf(AlarmClock.ACTION_SHOW_ALARMS, AlarmClock.ACTION_SET_ALARM)
        for (action in actions) {
            try {
                val resolved = pm.queryIntentActivities(Intent(action), PackageManager.MATCH_DEFAULT_ONLY)
                for (info in resolved) {
                    info.activityInfo?.packageName?.lowercase()?.let { found.add(it) }
                }
            } catch (_: Throwable) { }
        }
        return found
    }

    /**
     * Narrow allowlist used to gate the user's own blocklist, time limits and schedules.
     *
     * [isAlwaysAllowedPackage] is the Deep Focus suitcase allowlist. Reusing it for ordinary
     * blocking silently exempted clock / alarm / wellbeing apps, every package whose name
     * happens to contain "phone", and EVERY foreground app while a call or communication-mode
     * audio session was active (isInPhoneCall). A user blocklist must only step aside for the
     * real call surface.
     */
    fun isCriticalCallSurface(
        pkg: String,
        inPhoneCall: Boolean,
        defaultDialerPackage: String?
    ): Boolean = CallSurfacePolicy.isCriticalCallSurface(
        packageName = pkg,
        defaultDialerPackage = defaultDialerPackage,
        callInProgress = inPhoneCall
    )

    fun isTamperOrSettingsPackage(pkg: String): Boolean {
        val p = pkg.lowercase()
        if (p == "com.android.settings" || p.endsWith(".settings") || p.contains(".settings.")) return true
        if (p == "com.android.vending") return true
        return p.contains("packageinstaller") || p.contains("safecenter") || p.contains("securitycenter")
    }

    fun isAlwaysAllowedPackage(
        pkg: String,
        selfPackage: String,
        defaultDialerPackage: String?,
        defaultSmsPackage: String?,
        voipCallInProgress: Boolean,
        defaultAlarmPackages: Set<String> = emptySet(),
        defaultImePackage: String? = null
    ): Boolean {
        if (CallSurfacePolicy.isAlwaysAllowedDuringSession(
                packageName = pkg,
                selfPackage = selfPackage,
                defaultDialerPackage = defaultDialerPackage,
                defaultSmsPackage = defaultSmsPackage,
                voipCallInProgress = voipCallInProgress
            )
        ) return true

        // Active keyboard / IME
        val lower = pkg.lowercase()
        if (!defaultImePackage.isNullOrBlank() && lower == defaultImePackage.lowercase()) return true

        // Clock / Alarm (static OEM names + dynamically resolved AlarmClock handlers)
        if (lower in OEM_CLOCK_PACKAGES ||
            lower in defaultAlarmPackages ||
            lower.contains("deskclock") ||
            lower.contains("alarm") ||
            lower.contains("google.android.deskclock")
        ) return true

        // Emergency alerts & SIM toolkit
        return lower.contains("cellbroadcastreceiver") || lower.contains("stk")
    }
}
