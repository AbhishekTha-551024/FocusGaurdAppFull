package com.focusguard.app.domain.policy

import com.focusguard.app.utils.SafeNodeUtils

/**
 * Result of evaluating whether the current screen is a FocusGuard App-info or permission page
 * that must be blocked while protection is active.
 */
enum class AppInfoPermissionGuardMatch {
    /** No guard is needed (protection off, grace window active, or screen is unrelated). */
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
 * Key design decisions
 * --------------------
 * 1. STRUCTURAL FIRST: class-name matching is the primary signal – class names are robust to
 *    language, font scale, and display size.
 * 2. FocusGuard IDENTITY REQUIRED: a class-name match alone is NOT enough.  We also require
 *    FocusGuard's label or package id to appear in the visible node text, so we never
 *    false-positive on a neighbour app's identical-class page.
 * 3. OEM COVERAGE: matches Vivo/iQOO (VivoSubSettings), AOSP Settings, Google PermController,
 *    Xiaomi, Oppo/Realme, Samsung, OnePlus, and Huawei/Honor class patterns.
 * 4. RE-GRANT GRACE WINDOW: if the caller signals that the grace window is active (opened
 *    exclusively from FocusGuard's own JIT "Fix" button), the policy returns NONE so the user
 *    can re-grant a revoked permission without being trapped.
 * 5. NEVER BLOCKS OTHER APPS: visibility of the word "FocusGuard" / package id in the
 *    accessibility tree is a mandatory gating condition.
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
        "AppPermissionsFragment",
        "AppOpsDetails",
        "AppBatterySettings",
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

    /**
     * OEM / Google package prefixes/substrings whose events should be fed through this policy.
     * Any package matching ONE of these triggers the structural check.
     */
    private val GUARDED_PACKAGE_SUBSTRINGS = listOf(
        // Stock AOSP and Google
        "com.android.settings",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        // Vivo / iQOO
        "com.vivo.permissionmanager",
        "com.vivo.imanager",
        "com.vivo.abe",
        "com.iqoo.secure",
        // Xiaomi / MIUI / HyperOS
        "com.miui.securitycenter",
        "com.miui.securityadd",
        // Oppo / ColorOS / Realme / Oplus
        "com.coloros.safecenter",
        "com.oppo.safe",
        "com.oplus.safecenter",
        // OnePlus / OxygenOS
        "com.oneplus.security",
        // Samsung / One UI
        "com.samsung.android.lool",
        "com.samsung.android.sm",
        // Huawei / Honor / HarmonyOS
        "com.huawei.systemmanager",
        "com.hihonor.systemmanager"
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
        visibleText: String,          // caller should pass SafeNodeUtils.extractScreenTextFast() output (already lowercase)
        isProtectionActive: Boolean,
        isInReGrantGraceWindow: Boolean = false
    ): AppInfoPermissionGuardMatch {
        if (!isProtectionActive) return AppInfoPermissionGuardMatch.NONE

        // 1. Quick package gate – skip unrelated packages entirely
        val lowerPkg = pkg.lowercase()
        val isGuardedPackage = GUARDED_PACKAGE_SUBSTRINGS.any { lowerPkg.contains(it) }
        if (!isGuardedPackage) return AppInfoPermissionGuardMatch.NONE

        // 2. FocusGuard identity check – REQUIRED before any structural match
        val identityFound = SafeNodeUtils.containsTargetText(visibleText)
        if (!identityFound) return AppInfoPermissionGuardMatch.NONE

        val lowerClass = className.lowercase()

        // 3. App-info page (force stop / uninstall / clear data) – block unconditionally
        if (APP_INFO_CLASS_FRAGMENTS.any { lowerClass.contains(it.lowercase()) }) {
            return AppInfoPermissionGuardMatch.FOCUSGUARD_APP_INFO
        }

        // 4. Special-access permission toggle page
        if (SPECIAL_ACCESS_DETAIL_CLASS_FRAGMENTS.any { lowerClass.contains(it.lowercase()) }) {
            // Grace window allows user to re-grant through FocusGuard's own JIT gate
            if (isInReGrantGraceWindow) return AppInfoPermissionGuardMatch.NONE
            return AppInfoPermissionGuardMatch.FOCUSGUARD_SPECIAL_ACCESS
        }

        return AppInfoPermissionGuardMatch.NONE
    }

    /**
     * Returns true if [pkg] is one of the packages this policy monitors.
     * Used by event routers to decide whether to call [evaluate].
     */
    fun isMonitoredPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return GUARDED_PACKAGE_SUBSTRINGS.any { lower.contains(it) }
    }
}
