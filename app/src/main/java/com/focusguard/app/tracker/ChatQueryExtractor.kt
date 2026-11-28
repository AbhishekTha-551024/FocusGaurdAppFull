package com.focusguard.app.tracker

import android.text.InputType
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.domain.model.SearchFieldPolicy
import com.focusguard.app.utils.SafeNodeUtils
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Extracts active search queries, autocomplete dropdown items, and voice search transcriptions
 * across search apps (Google, Play Store, Launcher Search, YouTube, Social) while strictly
 * skipping password fields and sensitive/non-search personal inputs.
 */
@Singleton
class ChatQueryExtractor @Inject constructor() {

    private companion object {
        val SEARCH_HUB_PACKAGES = setOf(
            "com.google.android.googlequicksearchbox",
            "com.android.vending",
            "com.google.android.youtube",
            "com.vivo.globalsearch",
            "com.instagram.android",
            "com.facebook.katana",
            "com.reddit.frontpage",
            "com.twitter.android",
            "com.pinterest"
        )

        val UNIVERSAL_SEARCH_AND_SUGGESTION_IDS = listOf(
            "search_src_text",
            "search_edit_text",
            "search_input",
            "search_query",
            "query",
            "search_bar_text",
            "search_text",
            "et_search",
            "search_view",
            "com.google.android.googlequicksearchbox:id/googleapp_search_box",
            "com.google.android.googlequicksearchbox:id/search_box",
            "com.google.android.googlequicksearchbox:id/suggest_text",
            "com.android.vending:id/search_box_text_input",
            "com.android.vending:id/suggest_text"
        )
    }

    fun extractUniversalSearchOrInputQuery(
        rootNode: AccessibilityNodeInfo?,
        event: AccessibilityEvent?,
        pkg: String = ""
    ): String? {
        val targetPkg = pkg.ifBlank { rootNode?.packageName?.toString().orEmpty() }
        val isSearchHub = targetPkg.lowercase() in SEARCH_HUB_PACKAGES

        if (event != null && event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            val src = try { event.source } catch (_: Throwable) { null }
            val eligible = if (src != null) {
                isNodeEligibleSearchField(src, targetPkg, isSearchHub)
            } else {
                !event.isPassword && isSearchHub
            }
            val srcText = try { src?.text?.toString()?.trim() } catch (_: Throwable) { null }
            if (src != null) SafeNodeUtils.safeRecycle(src)
            if (!eligible) return null

            val eventText = event.text?.joinToString(" ")?.trim().orEmpty()
            if (eventText.isNotBlank()) return eventText
            if (!srcText.isNullOrBlank()) return srcText
        }

        if (rootNode == null) return null

        try {
            val focused = rootNode.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focused != null) {
                val eligible = isNodeEligibleSearchField(focused, targetPkg, isSearchHub)
                val fText = focused.text?.toString()?.trim()
                SafeNodeUtils.safeRecycle(focused)
                if (eligible && !fText.isNullOrBlank()) return fText
            }
        } catch (_: Throwable) {
        }

        for (resId in UNIVERSAL_SEARCH_AND_SUGGESTION_IDS) {
            try {
                val nodes = rootNode.findAccessibilityNodeInfosByViewId(resId)
                if (!nodes.isNullOrEmpty()) {
                    for (n in nodes) {
                        val safe = !isPasswordNode(n)
                        val txt = n.text?.toString()?.trim()
                        SafeNodeUtils.safeRecycle(n)
                        if (safe && !txt.isNullOrBlank()) return txt
                    }
                }
            } catch (_: Throwable) {
            }
        }

        return searchDynamicEditableOrFocused(rootNode, targetPkg, isSearchHub, maxDepth = 4, currentDepth = 0)
    }

    internal fun searchDynamicEditableOrFocused(
        node: AccessibilityNodeInfo?,
        pkg: String = "",
        isSearchHub: Boolean = true,
        maxDepth: Int = 4,
        currentDepth: Int = 0
    ): String? {
        if (node == null || currentDepth > maxDepth || !SafeNodeUtils.isInspectable(node)) return null
        try {
            if (!isPasswordNode(node) && (node.isEditable || node.isFocused) && node.className?.contains("EditText") == true) {
                if (isNodeEligibleSearchField(node, pkg, isSearchHub)) {
                    val text = node.text?.toString()?.trim()
                    if (!text.isNullOrBlank()) return text
                }
            }
            for (i in 0 until node.childCount) {
                val child = try { node.getChild(i) } catch (_: Throwable) { null } ?: continue
                val result = searchDynamicEditableOrFocused(child, pkg, isSearchHub, maxDepth, currentDepth + 1)
                SafeNodeUtils.safeRecycle(child)
                if (result != null) return result
            }
        } catch (_: Throwable) {
        }
        return null
    }

    private fun isNodeEligibleSearchField(node: AccessibilityNodeInfo, pkg: String, isSearchHub: Boolean): Boolean {
        if (isPasswordNode(node)) return false
        return SearchFieldPolicy.isEligibleForSearchScreening(
            packageName = pkg,
            isPassword = false,
            viewId = node.viewIdResourceName,
            hintText = node.hintText?.toString(),
            className = node.className?.toString(),
            isSearchEngineOrStoreOrSocial = isSearchHub
        )
    }

    private fun isPasswordNode(node: AccessibilityNodeInfo): Boolean {
        if (node.isPassword) return true
        val variation = node.inputType and InputType.TYPE_MASK_VARIATION
        val cls = node.inputType and InputType.TYPE_MASK_CLASS
        if (cls == InputType.TYPE_CLASS_TEXT && (
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            )
        ) return true
        return cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
    }
}
