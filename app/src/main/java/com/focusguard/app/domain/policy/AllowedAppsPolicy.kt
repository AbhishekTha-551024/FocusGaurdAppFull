package com.focusguard.app.domain.policy

import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.dial.DialDetentPolicy

enum class AllowedAppPreset {
    ESSENTIALS_ONLY,
    STUDY,
    WORK
}

data class EssentialAppEntry(
    val packageName: String,
    val label: String,
    val roleLabel: String
)

sealed interface SessionStartValidation {
    data class Valid(
        val durationMinutes: Int,
        val allowedPackages: Set<String>
    ) : SessionStartValidation

    data class InvalidDuration(val durationMinutes: Int) : SessionStartValidation
}

/**
 * Pure Kotlin policy governing Deep Focus allowed apps:
 * - Never allows tamper/settings/installer/store packages
 * - Prunes uninstalled apps
 * - Excludes essential system apps (always allowed implicitly as locked chips)
 * - Never auto-allows newly installed apps
 * - Permits an empty user selection (essentials-only session)
 */
object AllowedAppsPolicy {
    const val MAX_USER_APPS = 3

    fun limitSelection(packages: Iterable<String>): Set<String> =
        packages.asSequence().map { it.trim().lowercase() }.distinct().take(MAX_USER_APPS).toSet()

    fun canSelect(selectedPackages: Set<String>, packageName: String): Boolean =
        packageName.lowercase() in selectedPackages || selectedPackages.size < MAX_USER_APPS

    private val STUDY_KEYWORDS = listOf(
        "calc", "calendar", "note", "docs", "pdf", "reader",
        "dictionary", "anki", "notion", "obsidian", "translate"
    )

    private val WORK_KEYWORDS = listOf(
        "calendar", "note", "docs", "sheets", "mail", "gmail",
        "outlook", "slack", "teams", "zoom", "meet", "calc"
    )

    fun isForbiddenTamperPackage(packageName: String): Boolean {
        val p = packageName.trim().lowercase()
        if (p.isEmpty()) return true
        if (p == "com.android.settings" || p.endsWith(".settings") || p.contains(".settings.")) return true
        if (p == "com.android.vending") return true
        return p.contains("packageinstaller") || p.contains("safecenter") || p.contains("securitycenter")
    }

    fun pruneAndSanitize(
        selectedPackages: Set<String>,
        installedUserPackages: Set<String>,
        essentialPackages: Set<String>
    ): Set<String> {
        val installedLower = installedUserPackages.map { it.lowercase() }.toSet()
        val essentialLower = essentialPackages.map { it.lowercase() }.toSet()
        return selectedPackages.asSequence()
            .map { it.trim().lowercase() }
            .filter { pkg ->
                pkg.isNotEmpty() &&
                    pkg in installedLower &&
                    pkg !in essentialLower &&
                    !isForbiddenTamperPackage(pkg)
            }
            .let { limitSelection(it.asIterable()) }
    }

    fun sortAppsForPicker(
        apps: List<AppInfo>,
        selectedPackages: Set<String>
    ): List<AppInfo> {
        val selectedLower = selectedPackages.map { it.lowercase() }.toSet()
        return apps.sortedWith(
            compareByDescending<AppInfo> { it.packageName.lowercase() in selectedLower }
                .thenBy { it.appName.lowercase() }
                .thenBy { it.packageName.lowercase() }
        )
    }

    fun resolvePreset(
        preset: AllowedAppPreset,
        installedApps: List<AppInfo>,
        essentialPackages: Set<String>
    ): Set<String> {
        if (preset == AllowedAppPreset.ESSENTIALS_ONLY) return emptySet()
        val keywords = when (preset) {
            AllowedAppPreset.STUDY -> STUDY_KEYWORDS
            AllowedAppPreset.WORK -> WORK_KEYWORDS
            AllowedAppPreset.ESSENTIALS_ONLY -> return emptySet()
        }
        val essentialLower = essentialPackages.map { it.lowercase() }.toSet()
        return sortAppsForPicker(installedApps, emptySet()).asSequence()
            .filter { app ->
                val pkg = app.packageName.lowercase()
                val label = app.appName.lowercase()
                pkg !in essentialLower &&
                    !isForbiddenTamperPackage(pkg) &&
                    keywords.any { kw -> pkg.contains(kw) || label.contains(kw) }
            }
            .map { it.packageName.lowercase() }
            .let { limitSelection(it.asIterable()) }
    }

    fun validateSessionStart(
        durationMinutes: Int,
        selectedPackages: Set<String>,
        installedUserPackages: Set<String>,
        essentialPackages: Set<String>
    ): SessionStartValidation {
        if (durationMinutes !in DialDetentPolicy.MIN_MINUTES..DialDetentPolicy.MAX_MINUTES) {
            return SessionStartValidation.InvalidDuration(durationMinutes)
        }
        val sanitized = pruneAndSanitize(
            selectedPackages = selectedPackages,
            installedUserPackages = installedUserPackages,
            essentialPackages = essentialPackages
        )
        return SessionStartValidation.Valid(
            durationMinutes = durationMinutes,
            allowedPackages = sanitized
        )
    }
}
