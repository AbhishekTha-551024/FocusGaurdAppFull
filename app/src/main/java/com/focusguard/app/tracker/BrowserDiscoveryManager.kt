package com.focusguard.app.tracker

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.focusguard.app.domain.usecase.BrowserSupportTier
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Discovers installed web browsers via PackageManager (`ACTION_VIEW` http + `CATEGORY_BROWSABLE`)
 * and caches them in memory so the accessibility thread performs zero Binder IPC.
 */
@Singleton
class BrowserDiscoveryManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val registry: BrowserPackageRegistry
) {
    private val discoveredBrowserPackages = AtomicReference<Set<String>>(emptySet())

    init {
        refreshInstalledBrowsers()
    }

    fun refreshInstalledBrowsers(): Set<String> {
        val discovered = queryBrowsersFromPackageManager()
        discoveredBrowserPackages.set(discovered)
        return discovered
    }

    fun classify(packageName: String): BrowserSupportTier {
        val lower = packageName.lowercase()
        val selfLower = context.packageName.lowercase()
        if (lower.isBlank() || lower == selfLower || lower.startsWith("$selfLower.") || lower.startsWith("com.blockall.blocker") || lower in SYSTEM_EXCLUDED_PACKAGES) {
            return BrowserSupportTier.NON_BROWSER
        }
        if (registry.isSupportedBrowser(lower)) {
            return BrowserSupportTier.SUPPORTED
        }
        if (registry.isUnsupportedBrowser(lower)) {
            return BrowserSupportTier.UNSUPPORTED
        }
        if (lower in discoveredBrowserPackages.get()) {
            return BrowserSupportTier.UNKNOWN_BROWSER
        }
        return BrowserSupportTier.NON_BROWSER
    }

    private fun queryBrowsersFromPackageManager(): Set<String> {
        return try {
            val probeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
            val pm = context.packageManager
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(probeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(probeIntent, PackageManager.MATCH_ALL)
            }
            val selfLower = context.packageName.lowercase()
            resolved.mapNotNull { it.activityInfo?.packageName?.lowercase() }
                .filterNot { it == selfLower || it.startsWith("$selfLower.") || it.startsWith("com.blockall.blocker") || it in SYSTEM_EXCLUDED_PACKAGES }
                .toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    companion object {
        private val SYSTEM_EXCLUDED_PACKAGES = setOf(
            "android",
            "com.android.settings",
            "com.android.vending",
            "com.google.android.webview",
            "com.android.webview",
            "com.google.android.documentsui",
            "com.android.documentsui",
            "com.android.htmlviewer"
        )
    }
}
