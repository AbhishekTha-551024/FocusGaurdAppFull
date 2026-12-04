package com.focusguard.app.service.utils

import com.focusguard.app.utils.SafeNodeUtils

data class AccessibilitySwitchSnapshot(
    val title: String,
    val checked: Boolean
)

data class AccessibilityScreenSnapshot(
    val packageName: String,
    val className: String,
    val headerTexts: List<String> = emptyList(),
    val switchNodes: List<AccessibilitySwitchSnapshot> = emptyList(),
    val fullScreenText: String = "",
    val isSearchScreen: Boolean = false
)

/**
 * Pure Kotlin layered matcher for FocusGuard's Accessibility Service detail page across AOSP,
 * Pixel, Samsung, Xiaomi, Vivo, and generic text-only trees.
 * Must NEVER match the Accessibility list page, another app's service page, or App Info.
 */
object AccessibilityServiceScreenMatcher {

    /** Optional OEM/AOSP toolbar/switch-bar header resource-id hints (never generic row titles). */
    val DETAIL_HEADER_VIEW_IDS: List<String> = listOf(
        "com.android.settings:id/originui_vtoolbar_normal_title_rom14_0",
        "com.android.settings:id/switch_text",
        "com.android.settings:id/action_bar",
        "com.android.settings:id/collapsing_toolbar",
        "com.android.settings:id/entity_header_title",
        ":id/switch_text",
        ":id/action_bar_title"
    )

    private val DEFAULT_SERVICE_LABELS = listOf(
        "FocusGuard Screen Protection",
        "FocusGuard",
        "फोकसगार्ड",
        SafeNodeUtils.FOCUSGUARD_PACKAGE_ID
    )

    private val LIST_CLASS_INDICATORS = listOf(
        "AccessibilitySettingsActivity",
        "AccessibilitySettings"
    )

    private val DETAIL_CLASS_HINTS = listOf(
        "ToggleAccessibilityService",
        "AccessibilityServiceSettings",
        "AccessibilityDetails"
    )

    private val APP_INFO_EXCLUSIONS = listOf(
        "force stop",
        "clear storage",
        "clear data",
        "storage & cache",
        "mobile data & wi-fi",
        "battery usage",
        "data usage",
        "open by default",
        "unused app settings",
        "pause app activity if unused",
        "background power control",
        "फ़ोर्स स्टॉप",
        "forcer l'arrêt",
        "forzar detención",
        "erzwungenes beenden"
    )

    private val LIST_PAGE_EXCLUSIONS = listOf(
        "downloaded services",
        "downloaded apps",
        "downloaded tools",
        "installed services",
        "more downloaded services",
        "accessibility shortcuts",
        "color and motion",
        "increase contrast",
        "mono audio",
        "talkback",
        "select to speak",
        // Device Admin & Special App Access lists (note: keep bare "device admin" excluded
        // from this list because FocusGuard's own service description mentions "Device Admin screens").
        "device admin app",
        "device admin apps",
        "device administrators",
        "this administrator is active",
        "special app access",
        "display over other apps",
        "appear on top",
        "usage access",
        "usage data access",
        "modify system settings",
        "install unknown apps",
        "notification access",
        "डिवाइस एडमिन ऐप्स",
        "डाउनलोड की गई सेवाएं",
        "servicios descargados",
        "services téléchargés",
        "heruntergeladene dienste"
    )

    private val DETAIL_CONTEXT_CUES = listOf(
        "use service",
        "use focusguard",
        "shortcut",
        "more focusguard",
        "stop focusguard",
        "options",
        "app info",
        "शॉर्टकट",
        "इस सेवा का इस्तेमाल",
        "usar servicio",
        "utilizar",
        "utiliser",
        "dienst verwenden",
        "gunakan layanan",
        "aktifkan"
    )

    fun isExplicitNonDetailSettingsScreen(
        snapshot: AccessibilityScreenSnapshot,
        serviceLabels: List<String> = DEFAULT_SERVICE_LABELS
    ): Boolean {
        if (!PackageClassifier.isSettingsPackage(snapshot.packageName.lowercase())) return false
        if (isFocusGuardServiceDetailScreen(snapshot, serviceLabels)) return false
        if (snapshot.isSearchScreen) return true
        val cls = snapshot.className
        val hasDetailClassHint = DETAIL_CLASS_HINTS.any { cls.contains(it, ignoreCase = true) }
        val lowerFull = snapshot.fullScreenText.lowercase()
        if (isListOrAppInfoScreen(cls, lowerFull, hasDetailClassHint)) return true
        val normalizedLabels = serviceLabels.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        return !hasDetailClassHint && countOtherAppSwitches(snapshot, normalizedLabels) >= 2
    }

    fun isFocusGuardServiceDetailScreen(
        snapshot: AccessibilityScreenSnapshot,
        serviceLabels: List<String> = DEFAULT_SERVICE_LABELS
    ): Boolean {
        if (!PackageClassifier.isSettingsPackage(snapshot.packageName.lowercase())) return false
        if (snapshot.isSearchScreen) return false

        val cls = snapshot.className
        val hasDetailClassHint = DETAIL_CLASS_HINTS.any { cls.contains(it, ignoreCase = true) }
        val lowerFull = snapshot.fullScreenText.lowercase()
        val combinedHeaders = snapshot.headerTexts.map { it.trim().lowercase() }.filter { it.isNotEmpty() }

        // Never hijack App Info (Guard 4.3 owns App Info destructive buttons).
        val primaryHeader = combinedHeaders.firstOrNull()
        if (primaryHeader == "app info" || primaryHeader == "ऐप जानकारी") return false
        if (isListOrAppInfoScreen(cls, lowerFull, hasDetailClassHint)) return false

        val normalizedLabels = serviceLabels.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (!hasDetailClassHint && countOtherAppSwitches(snapshot, normalizedLabels) >= 2) return false

        // Page must explicitly identify FocusGuard (header/toolbar, switch row title, or "Use <FocusGuard>" text).
        val headerMatchesFocusGuard = combinedHeaders.any { header ->
            normalizedLabels.any { label -> header.contains(label) }
        }
        val switchMatchesFocusGuard = snapshot.switchNodes.any { sw ->
            val t = sw.title.lowercase()
            normalizedLabels.any { label -> t.contains(label) }
        }
        val usePhraseMatchesFocusGuard = normalizedLabels.any { label ->
            lowerFull.contains("use $label") || lowerFull.contains(label)
        } && (combinedHeaders.any { it.contains("focusguard") || it.contains("screen protection") } ||
            snapshot.switchNodes.isNotEmpty() ||
            hasDetailClassHint)

        val targetsFocusGuard = headerMatchesFocusGuard || switchMatchesFocusGuard || usePhraseMatchesFocusGuard
        if (!targetsFocusGuard) return false

        // Confirm it is an actual detail page (toolbar header, detail context cues, or detail
        // class hint), never an unrelated multi-app switch list wrapped in FrameLayout.
        val hasToggleSwitch = snapshot.switchNodes.isNotEmpty()
        val hasDetailContext = DETAIL_CONTEXT_CUES.any { lowerFull.contains(it) }
        return (hasToggleSwitch && (headerMatchesFocusGuard || hasDetailContext || hasDetailClassHint)) ||
            (headerMatchesFocusGuard && hasDetailContext) ||
            (hasDetailClassHint && usePhraseMatchesFocusGuard)
    }

    private fun isListOrAppInfoScreen(
        cls: String,
        lowerFull: String,
        hasDetailClassHint: Boolean
    ): Boolean {
        if (!hasDetailClassHint && LIST_CLASS_INDICATORS.any {
                cls.equals(it, ignoreCase = true) || cls.endsWith(".$it", ignoreCase = true)
            }
        ) {
            return true
        }
        return APP_INFO_EXCLUSIONS.any { lowerFull.contains(it) } ||
            LIST_PAGE_EXCLUSIONS.any { lowerFull.contains(it) }
    }

    private fun countOtherAppSwitches(
        snapshot: AccessibilityScreenSnapshot,
        normalizedLabels: List<String>
    ): Int = snapshot.switchNodes.count { sw ->
        val t = sw.title.trim().lowercase()
        t.isNotEmpty() &&
            normalizedLabels.none { label -> t.contains(label) } &&
            !t.contains("use service") &&
            !t.contains("shortcut") &&
            t !in setOf("on", "off", "enable", "enabled")
    }
}
