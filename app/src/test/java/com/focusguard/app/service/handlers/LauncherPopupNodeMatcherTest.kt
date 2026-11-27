package com.focusguard.app.service.handlers

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherPopupNodeMatcherTest {

    private val screenW = 1080
    private val screenH = 2400

    @Test
    fun `Launcher3 popup with FocusGuard label in container is detected and blocked`() {
        val root = LauncherNodeSnapshot(
            bounds = LauncherBounds(0, 0, 1080, 2400),
            children = listOf(
                LauncherNodeSnapshot(
                    text = "YouTube",
                    bounds = LauncherBounds(50, 900, 290, 1180)
                ),
                LauncherNodeSnapshot(
                    viewId = "com.android.launcher3:id/popup_container",
                    bounds = LauncherBounds(80, 580, 620, 880),
                    children = listOf(
                        LauncherNodeSnapshot(text = "FocusGuard"),
                        LauncherNodeSnapshot(text = "App info"),
                        LauncherNodeSnapshot(text = "Uninstall")
                    )
                )
            )
        )

        val popup = LauncherPopupNodeMatcher.findPopupContainer(root, screenW, screenH)
        assertNotNull(popup)
        assertTrue(
            LauncherPopupNodeMatcher.isPopupForFocusGuard(
                root = root,
                popupNode = popup,
                isLatchActive = false
            )
        )
    }

    @Test
    fun `One UI quick-option popup over visible FocusGuard icon is detected without Vivo geometry`() {
        val fgIcon = LauncherBounds(40, 1000, 280, 1260)
        val chromeIcon = LauncherBounds(540, 1000, 780, 1260)
        val root = LauncherNodeSnapshot(
            bounds = LauncherBounds(0, 0, 1080, 2400),
            children = listOf(
                LauncherNodeSnapshot(text = "FocusGuard", bounds = fgIcon),
                LauncherNodeSnapshot(text = "Chrome", bounds = chromeIcon),
                LauncherNodeSnapshot(
                    viewId = "com.sec.android.app.launcher:id/quick_option_container",
                    bounds = LauncherBounds(30, 620, 520, 960),
                    children = listOf(
                        LauncherNodeSnapshot(text = "Select"),
                        LauncherNodeSnapshot(text = "Remove"),
                        LauncherNodeSnapshot(text = "Uninstall")
                    )
                )
            )
        )

        val popup = LauncherPopupNodeMatcher.findPopupContainer(root, screenW, screenH)
        assertNotNull(popup)
        assertTrue(
            LauncherPopupNodeMatcher.isPopupForFocusGuard(
                root = root,
                popupNode = popup,
                isLatchActive = false,
                cachedFgIconBounds = fgIcon,
                isCachedBoundsFresh = true
            )
        )
    }

    @Test
    fun `MIUI shortcut menu with vacated FocusGuard icon slot is detected`() {
        val fgIcon = LauncherBounds(40, 1000, 280, 1260)
        val youtubeIcon = LauncherBounds(540, 1000, 780, 1260)
        val root = LauncherNodeSnapshot(
            bounds = LauncherBounds(0, 0, 1080, 2400),
            children = listOf(
                // FocusGuard slot was vacated while popup is open; only YouTube remains labelled
                LauncherNodeSnapshot(text = "YouTube", bounds = youtubeIcon),
                LauncherNodeSnapshot(
                    viewId = "com.miui.home:id/shortcut_menu",
                    bounds = LauncherBounds(30, 720, 480, 980),
                    children = listOf(
                        LauncherNodeSnapshot(text = "App info"),
                        LauncherNodeSnapshot(text = "Uninstall")
                    )
                )
            )
        )

        val popup = LauncherPopupNodeMatcher.findPopupContainer(root, screenW, screenH)
        assertNotNull(popup)
        assertTrue(
            LauncherPopupNodeMatcher.isPopupForFocusGuard(
                root = root,
                popupNode = popup,
                isLatchActive = false,
                cachedFgIconBounds = fgIcon,
                isCachedBoundsFresh = true
            )
        )
    }

    @Test
    fun `text-only launcher tree detects FocusGuard uninstall popup`() {
        val root = LauncherNodeSnapshot(
            children = listOf(
                LauncherNodeSnapshot(text = "FocusGuard"),
                LauncherNodeSnapshot(
                    children = listOf(
                        LauncherNodeSnapshot(text = "App info"),
                        LauncherNodeSnapshot(text = "Remove"),
                        LauncherNodeSnapshot(text = "Uninstall")
                    )
                )
            )
        )

        val popup = LauncherPopupNodeMatcher.findPopupContainer(root, screenW, screenH)
        assertNotNull(popup)
        assertTrue(
            LauncherPopupNodeMatcher.isPopupForFocusGuard(
                root = root,
                popupNode = popup,
                isLatchActive = false
            )
        )
    }

    @Test
    fun `other-app popup must NOT trigger even when FocusGuard icon sits nearby on desktop`() {
        val fgIcon = LauncherBounds(40, 1000, 280, 1260)
        val chromeIcon = LauncherBounds(320, 1000, 560, 1260)
        val root = LauncherNodeSnapshot(
            bounds = LauncherBounds(0, 0, 1080, 2400),
            children = listOf(
                LauncherNodeSnapshot(text = "FocusGuard", bounds = fgIcon),
                LauncherNodeSnapshot(text = "Chrome", bounds = chromeIcon),
                LauncherNodeSnapshot(
                    viewId = "com.android.launcher3:id/popup_container",
                    bounds = LauncherBounds(310, 620, 820, 960),
                    children = listOf(
                        LauncherNodeSnapshot(text = "New incognito tab"),
                        LauncherNodeSnapshot(text = "App info")
                    )
                )
            )
        )

        val popup = LauncherPopupNodeMatcher.findPopupContainer(root, screenW, screenH)
        assertNotNull(popup)
        assertFalse(
            LauncherPopupNodeMatcher.isPopupForFocusGuard(
                root = root,
                popupNode = popup,
                isLatchActive = false,
                cachedFgIconBounds = fgIcon,
                isCachedBoundsFresh = true
            )
        )
    }
}
