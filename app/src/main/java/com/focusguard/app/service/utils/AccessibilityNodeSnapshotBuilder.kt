package com.focusguard.app.service.utils

import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.utils.SafeNodeUtils
import java.util.ArrayDeque

/**
 * Extracts a lightweight [AccessibilityScreenSnapshot] from an [AccessibilityNodeInfo] tree so
 * [AccessibilityServiceScreenMatcher] stays pure Kotlin with zero android.* dependencies.
 */
object AccessibilityNodeSnapshotBuilder {

    private const val MAX_TRAVERSE_NODES = 120

    fun build(
        rootNode: AccessibilityNodeInfo?,
        packageName: String,
        className: String,
        fullScreenText: String,
        isSearchScreenResolver: (hasFocusedSearchControl: Boolean) -> Boolean
    ): AccessibilityScreenSnapshot {
        if (rootNode == null) {
            return AccessibilityScreenSnapshot(
                packageName = packageName,
                className = className,
                fullScreenText = fullScreenText,
                isSearchScreen = isSearchScreenResolver(false)
            )
        }

        val headerTexts = linkedSetOf<String>()
        for (viewId in AccessibilityServiceScreenMatcher.DETAIL_HEADER_VIEW_IDS) {
            for ((text, desc) in SafeNodeUtils.queryNodeTextPairs(rootNode, viewId)) {
                text?.trim()?.takeIf { it.isNotEmpty() }?.let { headerTexts += it }
                desc?.trim()?.takeIf { it.isNotEmpty() }?.let { headerTexts += it }
            }
        }

        val switchNodes = mutableListOf<AccessibilitySwitchSnapshot>()
        var hasFocusedSearchControl = false
        var visited = 0
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(rootNode)

        while (queue.isNotEmpty() && visited < MAX_TRAVERSE_NODES) {
            val current = queue.removeFirst()
            visited++

            if (current.isEditable && current.isFocused) {
                hasFocusedSearchControl = true
            }

            val clsName = current.className?.toString().orEmpty()
            val isSwitchLike = current.isCheckable ||
                clsName.contains("Switch", ignoreCase = true)
            if (isSwitchLike) {
                val ownText = listOfNotNull(
                    current.text?.toString(),
                    current.contentDescription?.toString()
                ).joinToString(" ").trim()
                val title = ownText.ifEmpty { extractParentRowText(current) }
                switchNodes += AccessibilitySwitchSnapshot(
                    title = title,
                    checked = current.isChecked
                )
            }

            val childCount = current.childCount.coerceAtMost(40)
            for (i in 0 until childCount) {
                val child = try { current.getChild(i) } catch (_: Throwable) { null }
                if (child != null) queue.add(child)
            }
            if (current != rootNode) {
                SafeNodeUtils.safeRecycle(current)
            }
        }

        return AccessibilityScreenSnapshot(
            packageName = packageName,
            className = className,
            headerTexts = headerTexts.toList(),
            switchNodes = switchNodes,
            fullScreenText = fullScreenText,
            isSearchScreen = isSearchScreenResolver(hasFocusedSearchControl)
        )
    }

    private fun extractParentRowText(node: AccessibilityNodeInfo): String {
        val parent = try { node.parent } catch (_: Throwable) { null } ?: return ""
        return try {
            val sb = StringBuilder()
            val count = parent.childCount.coerceAtMost(10)
            for (i in 0 until count) {
                val sibling = try { parent.getChild(i) } catch (_: Throwable) { null } ?: continue
                try {
                    sibling.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        if (sb.isNotEmpty()) sb.append(' ')
                        sb.append(it)
                    }
                } finally {
                    SafeNodeUtils.safeRecycle(sibling)
                }
            }
            sb.toString()
        } finally {
            SafeNodeUtils.safeRecycle(parent)
        }
    }
}
