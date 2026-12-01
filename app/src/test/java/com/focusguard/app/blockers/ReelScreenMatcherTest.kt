package com.focusguard.app.blockers

import com.focusguard.app.core.model.ReelTargetRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelScreenMatcherTest {

    private val screenW = 1080
    private val screenH = 2408

    @Test
    fun `Facebook v588 obfuscated Reels tab and full-screen Reel player are blocked`() {
        val root = ReelNodeSnapshot(
            className = "android.widget.FrameLayout",
            bounds = ReelBounds(0, 0, screenW, screenH),
            children = listOf(
                ReelNodeSnapshot(
                    className = "androidx.recyclerview.widget.RecyclerView",
                    isScrollable = true,
                    bounds = ReelBounds(0, 233, screenW, 2292),
                    children = listOf(
                        ReelNodeSnapshot(
                            className = "android.widget.Button",
                            contentDescription = "Reel",
                            bounds = ReelBounds(0, 233, screenW, 2292)
                        ),
                        ReelNodeSnapshot(
                            className = "android.widget.FrameLayout",
                            contentDescription = "Tap to show video controls",
                            bounds = ReelBounds(0, 233, screenW, 2292)
                        ),
                        ReelNodeSnapshot(
                            className = "android.widget.Button",
                            contentDescription = "View Chloe David's reels",
                            bounds = ReelBounds(33, 1881, 132, 1980)
                        )
                    )
                ),
                ReelNodeSnapshot(
                    className = "android.app.ActionBar\$Tab",
                    contentDescription = "Reels, tab 1 of 6",
                    isSelected = true,
                    bounds = ReelBounds(0, 231, 180, 352)
                )
            )
        )

        assertTrue(
            ReelScreenMatcher.isDetected(
                event = ReelEventSignals(ReelTargetRegistry.FACEBOOK_PACKAGE),
                root = root,
                targetPackage = ReelTargetRegistry.FACEBOOK_PACKAGE,
                screenWidth = screenW,
                screenHeight = screenH
            )
        )
    }

    @Test
    fun `Facebook Home Feed with offscreen Reels page in ViewPager is NOT blocked`() {
        val root = ReelNodeSnapshot(
            className = "android.widget.FrameLayout",
            bounds = ReelBounds(0, 0, screenW, screenH),
            children = listOf(
                // Offscreen Reels subtree kept in ViewPager with right <= 0
                ReelNodeSnapshot(
                    className = "android.widget.Button",
                    contentDescription = "Reel",
                    bounds = ReelBounds(0, 233, 0, 2292)
                ),
                ReelNodeSnapshot(
                    className = "android.widget.Button",
                    contentDescription = "Like button. Double tap and hold to react",
                    bounds = ReelBounds(0, 1478, 0, 1588)
                ),
                // Active Home Feed tab and Story tray
                ReelNodeSnapshot(
                    className = "android.app.ActionBar\$Tab",
                    contentDescription = "Reels, tab 1 of 6",
                    isSelected = false,
                    bounds = ReelBounds(0, 231, 180, 352)
                ),
                ReelNodeSnapshot(
                    className = "android.app.ActionBar\$Tab",
                    contentDescription = "Home, tab 2 of 6, 1 new",
                    isSelected = true,
                    bounds = ReelBounds(180, 231, 360, 352)
                ),
                ReelNodeSnapshot(
                    className = "androidx.recyclerview.widget.RecyclerView",
                    viewId = "list",
                    isScrollable = true,
                    bounds = ReelBounds(0, 110, screenW, 2292),
                    children = listOf(
                        ReelNodeSnapshot(
                            className = "android.view.ViewGroup",
                            contentDescription = "Story tray",
                            bounds = ReelBounds(0, 110, screenW, 458)
                        )
                    )
                )
            )
        )

        assertFalse(
            ReelScreenMatcher.isDetected(
                event = ReelEventSignals(ReelTargetRegistry.FACEBOOK_PACKAGE),
                root = root,
                targetPackage = ReelTargetRegistry.FACEBOOK_PACKAGE,
                screenWidth = screenW,
                screenHeight = screenH
            )
        )
    }

    @Test
    fun `Facebook shared Reel link or feed card opened full-screen without Reels tab is blocked`() {
        val root = ReelNodeSnapshot(
            className = "android.widget.FrameLayout",
            bounds = ReelBounds(0, 0, screenW, screenH),
            children = listOf(
                ReelNodeSnapshot(
                    className = "androidx.viewpager2.widget.ViewPager2",
                    isScrollable = true,
                    bounds = ReelBounds(0, 0, screenW, 2292),
                    children = listOf(
                        ReelNodeSnapshot(
                            className = "android.widget.SeekBar",
                            contentDescription = "Playback position",
                            bounds = ReelBounds(0, 2233, screenW, 2292)
                        ),
                        ReelNodeSnapshot(
                            className = "android.widget.Button",
                            contentDescription = "Like button",
                            bounds = ReelBounds(948, 1478, 1080, 1588)
                        ),
                        ReelNodeSnapshot(
                            className = "android.widget.Button",
                            contentDescription = "714 comments",
                            bounds = ReelBounds(948, 1647, 1080, 1816)
                        ),
                        ReelNodeSnapshot(
                            className = "android.widget.Button",
                            contentDescription = "Share, 80 shares",
                            bounds = ReelBounds(948, 1816, 1080, 1985)
                        )
                    )
                )
            )
        )

        assertTrue(
            ReelScreenMatcher.isDetected(
                event = ReelEventSignals(ReelTargetRegistry.FACEBOOK_LITE_PACKAGE),
                root = root,
                targetPackage = ReelTargetRegistry.FACEBOOK_LITE_PACKAGE,
                screenWidth = screenW,
                screenHeight = screenH
            )
        )
    }

    @Test
    fun `Facebook small inline Feed Reel card is NOT blocked until tapped full-screen`() {
        val root = ReelNodeSnapshot(
            className = "android.widget.FrameLayout",
            bounds = ReelBounds(0, 0, screenW, screenH),
            children = listOf(
                ReelNodeSnapshot(
                    className = "android.widget.Button",
                    contentDescription = "Reel",
                    bounds = ReelBounds(33, 600, 520, 1320)
                )
            )
        )

        assertFalse(
            ReelScreenMatcher.isDetected(
                event = ReelEventSignals(ReelTargetRegistry.FACEBOOK_PACKAGE),
                root = root,
                targetPackage = ReelTargetRegistry.FACEBOOK_PACKAGE,
                screenWidth = screenW,
                screenHeight = screenH
            )
        )
    }

    @Test
    fun `Facebook Home Feed with large inline Reels shelf and Original audio post is NOT blocked`() {
        val root = ReelNodeSnapshot(
            className = "android.widget.FrameLayout",
            bounds = ReelBounds(0, 0, screenW, screenH),
            children = listOf(
                ReelNodeSnapshot(
                    className = "android.app.ActionBar\$Tab",
                    contentDescription = "Home, tab 2 of 6",
                    isSelected = true,
                    bounds = ReelBounds(180, 231, 360, 352)
                ),
                ReelNodeSnapshot(
                    className = "androidx.recyclerview.widget.RecyclerView",
                    isScrollable = true,
                    bounds = ReelBounds(0, 280, screenW, 2292),
                    children = listOf(
                        ReelNodeSnapshot(
                            className = "android.view.ViewGroup",
                            contentDescription = "Facebook Reels",
                            bounds = ReelBounds(0, 360, screenW, 2000)
                        ),
                        ReelNodeSnapshot(
                            className = "android.widget.TextView",
                            text = "Original audio",
                            bounds = ReelBounds(60, 1850, 420, 1910)
                        )
                    )
                )
            )
        )

        assertFalse(
            ReelScreenMatcher.isDetected(
                event = ReelEventSignals(
                    packageName = ReelTargetRegistry.FACEBOOK_PACKAGE,
                    contentDescription = "Original audio",
                    sourceBounds = ReelBounds(0, 280, screenW, 2100)
                ),
                root = root,
                targetPackage = ReelTargetRegistry.FACEBOOK_PACKAGE,
                screenWidth = screenW,
                screenHeight = screenH
            )
        )
    }

    @Test
    fun `YouTube Shorts inside Vivo floating window and Split-Screen are detected relative to window viewport`() {
        val floatingRoot = ReelNodeSnapshot(
            className = "android.widget.FrameLayout",
            bounds = ReelBounds(135, 471, 945, 1821),
            children = listOf(
                ReelNodeSnapshot(
                    viewId = "com.google.android.youtube:id/reel_recycler",
                    className = "androidx.recyclerview.widget.RecyclerView",
                    bounds = ReelBounds(135, 587, 945, 1821)
                )
            )
        )
        assertTrue(
            ReelScreenMatcher.isDetected(
                event = ReelEventSignals(ReelTargetRegistry.YOUTUBE_PACKAGE),
                root = floatingRoot,
                targetPackage = ReelTargetRegistry.YOUTUBE_PACKAGE,
                screenWidth = screenW,
                screenHeight = screenH
            )
        )

        val splitBottomRoot = ReelNodeSnapshot(
            className = "android.widget.FrameLayout",
            bounds = ReelBounds(0, 1213, screenW, screenH),
            children = listOf(
                ReelNodeSnapshot(
                    viewId = "com.google.android.youtube:id/reel_recycler",
                    className = "androidx.recyclerview.widget.RecyclerView",
                    bounds = ReelBounds(0, 1213, screenW, screenH)
                )
            )
        )
        assertTrue(
            ReelScreenMatcher.isDetected(
                event = ReelEventSignals(ReelTargetRegistry.YOUTUBE_PACKAGE),
                root = splitBottomRoot,
                targetPackage = ReelTargetRegistry.YOUTUBE_PACKAGE,
                screenWidth = screenW,
                screenHeight = screenH
            )
        )
    }

    @Test
    fun `YouTube Home Feed card inside floating window is NOT falsely flagged as Shorts`() {
        val floatingHomeRoot = ReelNodeSnapshot(
            className = "android.widget.FrameLayout",
            bounds = ReelBounds(135, 471, 945, 1821),
            children = listOf(
                ReelNodeSnapshot(
                    className = "android.view.ViewGroup",
                    contentDescription = "Shorts preview card",
                    bounds = ReelBounds(160, 700, 500, 1100)
                )
            )
        )
        assertFalse(
            ReelScreenMatcher.isDetected(
                event = ReelEventSignals(ReelTargetRegistry.YOUTUBE_PACKAGE),
                root = floatingHomeRoot,
                targetPackage = ReelTargetRegistry.YOUTUBE_PACKAGE,
                screenWidth = screenW,
                screenHeight = screenH
            )
        )
    }
}
