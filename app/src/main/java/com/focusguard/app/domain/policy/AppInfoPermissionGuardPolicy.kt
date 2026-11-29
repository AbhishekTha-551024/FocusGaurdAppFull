package com.focusguard.app.domain.policy

import com.focusguard.app.core.common.constants.OemPackages

/**
 * Result of evaluating whether the current screen is a FocusGuard App-info or permission page
 * that must be blocked while protection is active.
 */
enum class AppInfoPermissionGuardMatch {
    /** No guard is needed (protection off, unrelated screen, or a permission page in JIT grace). */
    NONE,

    /**
     * The screen IS FocusGuard's own App-info page (force stop / uninstall / clear data
     * buttons live here). Block unconditionally while protection is active.
     */
    FOCUSGUARD_APP_INFO,

    /**
     * The screen IS a per-app special-access toggle or permission detail page targeting
     * FocusGuard (e.g. "Display over other apps" toggle, Usage access toggle, etc.).
     * Block while protection is active, UNLESS the grace window is open.
     */
    FOCUSGUARD_SPECIAL_ACCESS
}

/**
 * Pure-Kotlin structural policy that decides whether to block access to FocusGuard's own
 * App-info or permission-management pages in OS Settings and OEM permission managers.
 *
 * Structural matching is preferred so language and font scale do not affect detection. The
 * caller supplies the identity check from the accessibility tree, keeping this policy pure Kotlin.
 */
object AppInfoPermissionGuardPolicy {

    // ── OEM class-name fragments covering App-info and special-access detail pages ──────────────

    /**
     * Class-name substrings that indicate a per-app special-access toggle/detail page.
     * On Vivo V2355 ALL such pages use VivoSubSettings; AOSP and other OEMs add their own.
     */
    private val SPECIAL_ACCESS_DETAIL_CLASS_FRAGMENTS = listOf(
        // Vivo / iQOO (all special-access sub-pages)
        "VivoSubSettings",
        // AOSP Settings
        "DrawOverlayDetails",
        "ManageOverlayPermission",
        "AppDrawOverlay",
        "UsageAccessDetails",
        "NotificationAccessDetails",
        "OverlaySettingsActivity",
        "ManageOverlayPermission",
        "ManageAppAllFilesAccess",
        "ManageExternalStorage",
        "AppPermissionDetails",
        "AppPermissionFragment",
        "AppPermissionsFragment",
        "AppOpsDetails",
        "AppBatterySettings",
        "Hibernation",
        // Samsung One UI
        "SamsungAccessibilitySettings",
        // Generic "permission" or "special access" detail fragments
        "PermissionDetail",
        "SpecialAppAccess"
    )

    /**
     * Class-name substrings that indicate the full App-info / App-details page (the one
     * that hosts Force Stop, Uninstall, Clear Data, Disable).
     */
    private val APP_INFO_CLASS_FRAGMENTS = listOf(
        "InstalledAppDetailsTop",
        "InstalledAppDetails",
        "AppDetailsActivity",
        "AppInfo",          // e.g. com.android.settings.applications.AppInfo
        "ApplicationDetail" // some OEM skins
    )

    private val GUARDED_PACKAGES = setOf(
        OemPackages.SETTINGS,
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller"
    ) + OemPackages.OEM_SECURITY_PACKAGES

    private val APP_INFO_TEXT_CUES = listOf(
        "app info",
        "app details",
        "application info",
        "ऐप जानकारी",
        "ऐप की जानकारी",
        "अनुप्रयोग जानकारी"
    )

    private val SPECIAL_ACCESS_TEXT_CUES = listOf(
        "display over other apps",
        "appear on top",
        "usage access",
        "usage data access",
        "notification access",
        "install unknown apps",
        "all files access",
        "pause app activity if unused",
        "special app access",
        "अन्य ऐप्स के ऊपर दिखाएं",
        "दूसरे ऐप्स के ऊपर दिखाएं",
        "उपयोग डेटा एक्सेस",
        "सूचनाओं तक पहुंच",
        "विशेष ऐप एक्सेस",
        "अज्ञात ऐप इंस्टॉल",
        "सभी फ़ाइलों तक पहुंच"
    )

    // ── Public entry point ───────────────────────────────────────────────────────────────────────

    /**
     * Evaluate whether the current screen requires a block.
     *
     * @param pkg                 foreground package name
     * @param className           foreground activity / fragment class name
     * @param visibleText         concatenated visible text from the accessibility tree (lowercase)
     * @param isProtectionActive  true if the user has protection ON and the lock is not expired
     * @param isInReGrantGraceWindow  true if FocusGuard's own JIT "Fix" button just opened a 90-s
     *                            grace window for the user to re-grant a revoked permission
     * @return [AppInfoPermissionGuardMatch] – NONE means no block is needed
     */
    fun evaluate(
        pkg: String,
        className: String,
        visibleText: String,
        isFocusGuardIdentityVisible: Boolean,
        isProtectionActive: Boolean,
        isInReGrantGraceWindow: Boolean = false
    ): AppInfoPermissionGuardMatch {
        if (!isProtectionActive) return AppInfoPermissionGuardMatch.NONE

        val lowerPkg = pkg.lowercase()
        val isGuardedPackage = GUARDED_PACKAGES.any {
            lowerPkg == it || lowerPkg.startsWith("$it.")
        }
        if (!isGuardedPackage) return AppInfoPermissionGuardMatch.NONE

        val lowerClass = className.lowercase()
        val lowerText = visibleText.lowercase()
        val structuralMatch = when {
            APP_INFO_CLASS_FRAGMENTS.any { lowerClass.contains(it.lowercase()) } ->
                AppInfoPermissionGuardMatch.FOCUSGUARD_APP_INFO
            SPECIAL_ACCESS_DETAIL_CLASS_FRAGMENTS.any { lowerClass.contains(it.lowercase()) } ->
                AppInfoPermissionGuardMatch.FOCUSGUARD_SPECIAL_ACCESS
            else -> when {
                APP_INFO_TEXT_CUES.any(lowerText::contains) ->
                    AppInfoPermissionGuardMatch.FOCUSGUARD_APP_INFO
                SPECIAL_ACCESS_TEXT_CUES.any(lowerText::contains) ->
                    AppInfoPermissionGuardMatch.FOCUSGUARD_SPECIAL_ACCESS
                else -> AppInfoPermissionGuardMatch.NONE
            }
        }
        if (structuralMatch == AppInfoPermissionGuardMatch.NONE) return structuralMatch
        if (!isFocusGuardIdentityVisible) return AppInfoPermissionGuardMatch.NONE
        if (
            isInReGrantGraceWindow &&
            structuralMatch == AppInfoPermissionGuardMatch.FOCUSGUARD_SPECIAL_ACCESS
        ) {
            return AppInfoPermissionGuardMatch.NONE
        }
        return structuralMatch
    }

    /**
     * Returns true if [pkg] is one of the packages this policy monitors.
     * Used by event routers to decide whether to call [evaluate].
     */
    fun isMonitoredPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return GUARDED_PACKAGES.any { lower == it || lower.startsWith("$it.") }
    }
}
