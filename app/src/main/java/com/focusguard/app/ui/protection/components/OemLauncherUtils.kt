package com.focusguard.app.ui.protection.components

import android.content.Context
import com.focusguard.app.utils.OemCompatibility
import com.focusguard.app.utils.OemFamily

/**
 * Compatibility bridge forwarding UI launch requests to [OemCompatibility].
 */
object OemLauncherUtils {

    fun requestIgnoreBatteryOptimization(context: Context) {
        OemCompatibility.requestBatteryOptimizationExemption(context)
    }

    @Suppress("UNUSED_PARAMETER")
    fun openOemAutostartSettings(context: Context, brand: OemFamily = OemCompatibility.getCurrentFamily()) {
        OemCompatibility.openAutostartSettings(context)
    }

    fun openAppDetailsSettings(context: Context) {
        OemCompatibility.openAppDetailsSettings(context)
    }
}
