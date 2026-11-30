package com.focusguard.app.service.handlers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class DebugDevOptionsGuardReceiver : BroadcastReceiver() {
    @Inject
    lateinit var settingsFeatureGuardHandler: SettingsFeatureGuardHandler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val bypass = intent.getBooleanExtra(EXTRA_BYPASS, false)
        settingsFeatureGuardHandler.debugBypassDevOptions = bypass
        Log.w(TAG, "DEBUG-ONLY S5 dev-options guard bypass set to $bypass")
    }

    private companion object {
        const val ACTION = "com.focusguard.app.DEBUG_DEV_OPTIONS_GUARD"
        const val EXTRA_BYPASS = "bypass"
        const val TAG = "FG:Settings"
    }
}
