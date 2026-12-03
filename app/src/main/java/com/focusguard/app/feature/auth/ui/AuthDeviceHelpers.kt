package com.focusguard.app.feature.auth.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log

private const val TAG = "AuthDeviceHelpers"

internal fun buildAddGoogleAccountIntents(): List<Intent> = listOf(
    Intent(Settings.ACTION_ADD_ACCOUNT).apply {
        putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
    },
    Intent(Settings.ACTION_ADD_ACCOUNT),
    Intent(Settings.ACTION_SYNC_SETTINGS)
)

internal fun launchAddGoogleAccount(
    context: Context,
    launcher: (Intent) -> Unit
): Boolean {
    for (intent in buildAddGoogleAccountIntents()) {
        try {
            if (context.packageManager.resolveActivity(intent, 0) != null) {
                launcher(intent)
                return true
            }
        } catch (e: ActivityNotFoundException) {
            Log.d(TAG, "Add-account activity missing: ${e.javaClass.simpleName}")
        } catch (e: Exception) {
            Log.d(TAG, "Add-account intent skipped: ${e.javaClass.simpleName}")
        }
    }
    return false
}
