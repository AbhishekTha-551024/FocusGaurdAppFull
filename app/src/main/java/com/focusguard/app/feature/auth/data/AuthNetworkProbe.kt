package com.focusguard.app.feature.auth.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

internal object AuthNetworkProbe {
    fun hasInternetCapability(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)
}
