package com.focusguard.app.utils

import android.content.Context
import android.util.Log
import android.widget.Toast

private const val TAG = "BatteryOptimization"

/**
 * Legacy type alias kept temporarily for source compatibility; prefer [OemFamily].
 */
typealias OemBrand = OemFamily

/**
 * Thin facade over [OemCompatibility] so callers that check or request battery exemption
 * keep their concise helper entry points without duplicating OEM checks or intent lists.
 */
object BatteryOptimizationHelper {

    fun getOemBrand(): OemFamily = OemCompatibility.getCurrentFamily()

    fun isBatteryOptimizationIgnored(context: Context): Boolean =
        OemCompatibility.isBatteryOptimizationIgnored(context)

    fun requestBatteryOptimizationExemption(context: Context) {
        OemCompatibility.requestBatteryOptimizationExemption(context)
    }

    fun openDirectBatterySettings(context: Context) {
        try {
            val toastText = OemCompatibility.getGuidanceProfile(context).shortToast
            Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to show battery guidance toast: ${e.message}")
        }
        OemCompatibility.openDirectBatterySettings(context)
    }

    fun openAutostartSettings(context: Context): Boolean =
        OemCompatibility.openAutostartSettings(context)

    fun openApplicationDetailsSettings(context: Context) {
        OemCompatibility.openAppDetailsSettings(context)
    }
}
