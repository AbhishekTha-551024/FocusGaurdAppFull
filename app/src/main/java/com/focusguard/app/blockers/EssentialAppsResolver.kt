package com.focusguard.app.blockers

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import com.focusguard.app.domain.policy.EssentialAppEntry

/**
 * Resolves device essential packages by Android role/intent (FocusGuard, Dialer/Emergency,
 * Clock/Alarms, active Keyboard/IME, System UI) so they are always allowed during Deep Focus
 * and displayed cleanly as locked chips in the Allowed Apps picker.
 */
object EssentialAppsResolver {

    private const val SYSTEM_UI_PACKAGE = "com.android.systemui"

    fun resolveActiveImePackage(context: Context): String? {
        return try {
            val raw = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            ) ?: return null
            ComponentName.unflattenFromString(raw)?.packageName?.lowercase()
        } catch (_: Throwable) {
            null
        }
    }

    fun resolveEssentialApps(context: Context): List<EssentialAppEntry> {
        val pm = context.packageManager
        val entries = LinkedHashMap<String, EssentialAppEntry>()

        fun addIfPresent(pkg: String?, roleLabel: String, fallbackName: String) {
            val normalized = pkg?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return
            if (entries.containsKey(normalized)) return
            val label = resolveLabel(pm, normalized) ?: fallbackName
            entries[normalized] = EssentialAppEntry(
                packageName = normalized,
                label = label,
                roleLabel = roleLabel
            )
        }

        // 1. FocusGuard itself
        addIfPresent(context.packageName, "FocusGuard", "FocusGuard")

        // 2. Default dialer / Phone & Emergency
        val dialerPkg = resolveDefaultDialer(context, pm)
        addIfPresent(dialerPkg, "Phone & Emergency", "Phone")

        // 3. Default SMS
        val smsPkg = try {
            Telephony.Sms.getDefaultSmsPackage(context)?.lowercase()
        } catch (_: Throwable) {
            null
        }
        addIfPresent(smsPkg, "Messages", "Messages")

        // 4. Clock / Alarm handler
        val alarmPkg = resolvePrimaryAlarmPackage(pm)
        addIfPresent(alarmPkg, "Clock & Alarms", "Clock")

        // 5. Active keyboard / IME
        val imePkg = resolveActiveImePackage(context)
        addIfPresent(imePkg, "Keyboard", "Keyboard")

        // 6. System UI
        addIfPresent(SYSTEM_UI_PACKAGE, "System UI", "System UI")

        return entries.values.toList()
    }

    private fun resolveDefaultDialer(context: Context, pm: PackageManager): String? {
        val telecomDialer = try {
            (context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)
                ?.defaultDialerPackage
                ?.lowercase()
        } catch (_: Throwable) {
            null
        }
        if (!telecomDialer.isNullOrBlank()) return telecomDialer
        return try {
            val resolved = pm.resolveActivity(Intent(Intent.ACTION_DIAL), PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName?.lowercase()
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolvePrimaryAlarmPackage(pm: PackageManager): String? {
        val actions = listOf(AlarmClock.ACTION_SHOW_ALARMS, AlarmClock.ACTION_SET_ALARM)
        for (action in actions) {
            try {
                val resolved = pm.queryIntentActivities(Intent(action), PackageManager.MATCH_DEFAULT_ONLY)
                val first = resolved.firstOrNull()?.activityInfo?.packageName?.lowercase()
                if (!first.isNullOrBlank()) return first
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun resolveLabel(pm: PackageManager, packageName: String): String? {
        return try {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString().takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }
}
