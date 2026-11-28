package com.focusguard.app.feature.session.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telecom.TelecomManager
import android.util.Log
import android.widget.Toast

internal object SessionDialerLauncher {
    private const val TAG = "FG:Service"

    fun launch(context: Context): Boolean {
        val defaultDialer = try {
            (context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage
        } catch (_: SecurityException) {
            null
        }
        val baseDialUri = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", "", null))
        val targeted = defaultDialer?.let { pkg ->
            Intent(baseDialUri).apply { setPackage(pkg) }
        }
        val intents = listOfNotNull(
            targeted,
            baseDialUri,
            Intent(Intent.ACTION_DIAL)
        )

        val pm = context.packageManager
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = try { intent.resolveActivity(pm) } catch (_: Exception) { null } ?: continue
            if (resolved.packageName == context.packageName) continue
            try {
                context.startActivity(intent)
                return true
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No activity handled dialer intent for ${resolved.packageName}", e)
            } catch (e: SecurityException) {
                Log.w(TAG, "Dialer launch denied for ${resolved.packageName}", e)
            }
        }

        Toast.makeText(context, "No phone dialer is available on this device.", Toast.LENGTH_LONG).show()
        return false
    }
}
