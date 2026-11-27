package com.focusguard.app.service.handlers

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.utils.SafeNodeUtils

/**
 * Converts a live [AccessibilityNodeInfo] tree into a bounded [LauncherNodeSnapshot] tree so
 * popup classification runs cleanly through pure [LauncherPopupNodeMatcher].
 */
internal object LauncherNodeSnapshotMapper {

    private const val MAX_SNAPSHOT_NODES = 400

    fun toSnapshot(node: AccessibilityNodeInfo?, maxNodes: Int = MAX_SNAPSHOT_NODES): LauncherNodeSnapshot? {
        if (node == null) return null
        val budget = intArrayOf(maxNodes)
        return buildRecursive(node, budget = budget)
    }

    private fun buildRecursive(
        node: AccessibilityNodeInfo,
        budget: IntArray
    ): LauncherNodeSnapshot {
        budget[0]--
        val rect = Rect()
        try {
            node.getBoundsInScreen(rect)
        } catch (_: Exception) {
            rect.setEmpty()
        }
        val childList = if (budget[0] > 0) {
            val count = node.childCount.coerceAtMost(64)
            buildList(count) {
                for (i in 0 until count) {
                    if (budget[0] <= 0) break
                    val child = try { node.getChild(i) } catch (_: Exception) { null }
                    if (child != null) {
                        add(buildRecursive(child, budget = budget))
                        SafeNodeUtils.safeRecycle(child)
                    }
                }
            }
        } else {
            emptyList()
        }

        return LauncherNodeSnapshot(
            viewId = try { node.viewIdResourceName } catch (_: Exception) { null },
            text = try { node.text?.toString() } catch (_: Exception) { null },
            contentDescription = try { node.contentDescription?.toString() } catch (_: Exception) { null },
            bounds = LauncherBounds(rect.left, rect.top, rect.right, rect.bottom),
            children = childList
        )
    }
}
