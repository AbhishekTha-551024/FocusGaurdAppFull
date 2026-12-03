package com.focusguard.app.service.handlers

import com.focusguard.app.BuildConfig

/**
 * Pure screen-coordinate bounds used to decouple launcher popup matching from android.graphics.Rect.
 */
data class LauncherBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val isEmpty: Boolean get() = width <= 0 || height <= 0
}

/**
 * Pure accessibility-node snapshot for launcher tree matching & JVM unit tests.
 */
data class LauncherNodeSnapshot(
    val viewId: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val bounds: LauncherBounds = LauncherBounds(0, 0, 0, 0),
    val children: List<LauncherNodeSnapshot> = emptyList()
)

internal object LauncherPopupConstants {

    val POPUP_CONTAINER_VIEW_IDS: List<String> = listOf(
        "com.android.launcher3:id/popup_container",
        "com.android.launcher3:id/deep_shortcuts_container",
        "com.android.launcher3:id/bottom_shortcuts_scroll_view",
        "com.android.launcher3:id/system_shortcut_icons",
        "com.google.android.apps.nexuslauncher:id/popup_container",
        "com.google.android.apps.nexuslauncher:id/deep_shortcuts_container",
        "com.sec.android.app.launcher:id/quick_option_container",
        "com.sec.android.app.launcher:id/popup_container",
        "com.sec.android.app.launcher:id/deep_shortcuts_container",
        "com.miui.home:id/popup_container",
        "com.miui.home:id/shortcut_menu",
        "com.miui.home:id/shortcuts_container",
        "com.android.launcher:id/popup_container",
        "com.oppo.launcher:id/popup_container",
        "com.bbk.launcher2:id/popup_container",
        ":id/popup_container",
        ":id/deep_shortcuts_container",
        ":id/quick_option_container",
        ":id/shortcut_menu"
    )

    val POPUP_ACTION_LABELS: List<String> = listOf(
        "uninstall", "delete", "remove", "app info", "app clone", "clone app",
        "clone", "dual app", "dual messenger", "app twin",
        "अनइंस्टॉल", "ऐप जानकारी", "क्लोन", "हटाएं",
        "desinstalar", "désinstaller", "deinstallieren"
    )

    val FOCUSGUARD_TOKENS: List<String> = listOf("focusguard", BuildConfig.APPLICATION_ID, "com.focusguard.app", "फोकसगार्ड")

    val DROP_TARGET_VIEW_IDS: List<String> = listOf(
        ":id/delete_target_text",
        ":id/uninstall_target_text",
        ":id/drop_target_bar",
        "com.miui.home:id/drag_target_bar",
        "com.sec.android.app.launcher:id/delete_target",
        "com.google.android.apps.nexuslauncher:id/delete_target_text"
    )

    val DROP_TARGET_UNINSTALL_LABELS: List<String> = listOf(
        "drop to uninstall", "drag to uninstall", "drag here to uninstall",
        "drag up to uninstall", "uninstall", "remove", "delete"
    )

    val DRAG_INDICATOR_VIEW_IDS: List<String> = listOf(
        ":id/menu_drag_left_shadow_tip",
        ":id/menu_drag_right_shadow_tip",
        ":id/drag_arrange_container",
        ":id/shake_drop_target_bar"
    )
}

internal object LauncherNodeTreeOps {

    fun findFirstByViewId(root: LauncherNodeSnapshot, targetViewIds: List<String>): LauncherNodeSnapshot? {
        for (targetId in targetViewIds) {
            var match: LauncherNodeSnapshot? = null
            visit(root, 300) { node ->
                if (match == null) {
                    val vid = node.viewId ?: ""
                    if (vid == targetId || (targetId.startsWith(":") && vid.endsWith(targetId))) {
                        match = node
                    }
                }
            }
            if (match != null) return match
        }
        return null
    }

    fun findPathToActionNode(
        root: LauncherNodeSnapshot,
        predicate: (String) -> Boolean
    ): List<LauncherNodeSnapshot>? {
        val current = mutableListOf<LauncherNodeSnapshot>()
        fun dfs(node: LauncherNodeSnapshot): List<LauncherNodeSnapshot>? {
            current.add(node)
            if (predicate("${node.text.orEmpty()} ${node.contentDescription.orEmpty()}")) {
                return current.toList()
            }
            for (child in node.children) {
                dfs(child)?.let { return it }
            }
            current.removeAt(current.lastIndex)
            return null
        }
        return dfs(root)
    }

    fun extractSubtreeText(node: LauncherNodeSnapshot): String {
        val sb = StringBuilder()
        visit(node, 150) { curr ->
            curr.text?.let { sb.append(it).append(' ') }
            curr.contentDescription?.let { sb.append(it).append(' ') }
        }
        return sb.toString().lowercase()
    }

    fun countSubtreeNodes(node: LauncherNodeSnapshot): Int {
        var count = 0
        visit(node, 200) { count++ }
        return count
    }

    fun visit(root: LauncherNodeSnapshot, limit: Int, visitor: (LauncherNodeSnapshot) -> Unit) {
        val queue = ArrayDeque<LauncherNodeSnapshot>()
        queue.addLast(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < limit) {
            val node = queue.removeFirst()
            visited++
            visitor(node)
            for (child in node.children) queue.addLast(child)
        }
    }
}
