package com.focusguard.app.service.utils

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityWindowInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.utils.SafeNodeUtils

/**
 * Detects expanded system shades, notification panels, and quick-settings / control-center overlays
 * using display-ratio bounds (`width >= widthPixels / 2` and `height >= heightPixels / 3`) instead of
 * brand- or screen-size-specific hardcoded pixel values.
 */
internal object SystemShadeDetector {
    private val SHADE_PACKAGES = setOf(
        "com.android.systemui",
        "com.vivo.systemuiplugin",
        "com.vivo.upslide"
    )

    fun isShadePackage(pkg: String): Boolean = pkg.lowercase() in SHADE_PACKAGES

    fun hasExpandedShade(service: AccessibilityService): Boolean {
        val dm = service.resources.displayMetrics
        val minWidth = dm.widthPixels / 2
        val minHeight = dm.heightPixels / 3
        val windows = try {
            service.windows
        } catch (_: Throwable) {
            null
        } ?: return false

        val rect = Rect()
        val ownPkg = service.packageName
        for (window in windows) {
            if (window.type != AccessibilityWindowInfo.TYPE_SYSTEM) continue
            if (!window.isFocused && !window.isActive) continue
            window.getBoundsInScreen(rect)
            if (rect.width() < minWidth || rect.height() < minHeight) continue
            val root = try { window.root } catch (_: Throwable) { null }
            val windowPkg = try { root?.packageName?.toString()?.lowercase() } catch (_: Throwable) { null }
            SafeNodeUtils.safeRecycle(root)
            if (windowPkg != null &&
                (windowPkg == ownPkg ||
                    windowPkg.startsWith(BuildConfig.APPLICATION_ID) ||
                    windowPkg.startsWith("com.blockall.blocker"))
            ) continue
            if (windowPkg == null || windowPkg in SHADE_PACKAGES || windowPkg == "android") {
                return true
            }
        }
        return false
    }
}
