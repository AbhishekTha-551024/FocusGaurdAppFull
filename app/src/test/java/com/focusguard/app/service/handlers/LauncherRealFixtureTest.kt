package com.focusguard.app.service.handlers

import com.focusguard.app.domain.policy.UninstallAttemptDecision
import com.focusguard.app.domain.policy.UninstallProtectionSnapshot
import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import com.focusguard.app.domain.usecase.ShouldBlockUninstallAttemptUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

class LauncherRealFixtureTest {

    private val screenW = 1080
    private val screenH = 2408
    private val vivoDensity = 3.0f
    private val vivoPkg = "com.android.launcher3"

    private fun useCase(enabled: Boolean = true, expired: Boolean = false) =
        ShouldBlockUninstallAttemptUseCase(
            stateProvider = object : UninstallProtectionStateProvider {
                override fun currentUninstallProtectionState() =
                    UninstallProtectionSnapshot(isEnabled = enabled, isTimedLockExpired = expired)
            }
        )

    private fun parseFixture(name: String): LauncherNodeSnapshot {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("launcher_fixtures/$name")) {
            "Missing test resource launcher_fixtures/$name"
        }
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(stream)
        val rootNodeEl = doc.documentElement.getElementsByTagName("node").item(0) as Element
        return elementToSnapshot(rootNodeEl)
    }

    private fun elementToSnapshot(el: Element): LauncherNodeSnapshot {
        val children = buildList {
            val nl = el.childNodes
            for (i in 0 until nl.length) {
                val child = nl.item(i)
                if (child is Element && child.tagName == "node") {
                    add(elementToSnapshot(child))
                }
            }
        }
        return LauncherNodeSnapshot(
            viewId = el.getAttribute("resource-id").ifBlank { null },
            text = el.getAttribute("text").ifBlank { null },
            contentDescription = el.getAttribute("content-desc").ifBlank { null },
            bounds = parseBounds(el.getAttribute("bounds")),
            children = children
        )
    }

    private fun parseBounds(raw: String): LauncherBounds {
        val nums = Regex("-?\\d+").findAll(raw).map { it.value.toInt() }.toList()
        if (nums.size != 4) return LauncherBounds(0, 0, 0, 0)
        return LauncherBounds(nums[0], nums[1], nums[2], nums[3])
    }

    private fun stripNodeByText(node: LauncherNodeSnapshot, targetText: String): LauncherNodeSnapshot {
        val kept = node.children
            .filterNot {
                it.text.equals(targetText, ignoreCase = true) ||
                    it.contentDescription.equals(targetText, ignoreCase = true)
            }
            .map { stripNodeByText(it, targetText) }
        return node.copy(children = kept)
    }

    private fun withExtraNode(root: LauncherNodeSnapshot, extra: LauncherNodeSnapshot): LauncherNodeSnapshot =
        root.copy(children = root.children + extra)

    private fun evaluateHoldAttempt(
        root: LauncherNodeSnapshot,
        fgSlot: LauncherBounds?,
        fresh: Boolean = true,
        launcherPkg: String? = vivoPkg,
        enabled: Boolean = true,
        expired: Boolean = false,
        adminActive: Boolean = true
    ): UninstallAttemptDecision {
        val popup = LauncherPopupNodeMatcher.findPopupContainer(root, screenW, screenH)
        val isFgPopup = LauncherPopupNodeMatcher.isPopupForFocusGuard(
            root = root,
            popupNode = popup,
            isLatchActive = false,
            cachedFgIconBounds = fgSlot,
            isCachedBoundsFresh = fresh,
            launcherPackage = launcherPkg,
            density = vivoDensity
        )
        return useCase(enabled = enabled, expired = expired)(
            isDeviceAdminActive = adminActive,
            isLauncherPopupForFocusGuard = isFgPopup
        )
    }

    @Test
    fun `fg_try settled frame blocks FocusGuard hold with Vivo profile and generic default path`() {
        val root = parseFixture("fg_try.xml")
        val fgSlot = LauncherBounds(539, 161, 792, 442)

        assertTrue(evaluateHoldAttempt(root, fgSlot, launcherPkg = vivoPkg) is UninstallAttemptDecision.Block)
        assertTrue(evaluateHoldAttempt(root, fgSlot, launcherPkg = null) is UninstallAttemptDecision.Block)
    }

    @Test
    fun `fg_try transient first frame with FocusGuard still momentarily visible blocks Hold`() {
        val settled = parseFixture("fg_try.xml")
        val fgSlot = LauncherBounds(539, 161, 792, 442)
        val transient = withExtraNode(
            settled,
            LauncherNodeSnapshot(text = "FocusGuard", contentDescription = "FocusGuard", bounds = fgSlot)
        )

        assertTrue(evaluateHoldAttempt(transient, fgSlot, launcherPkg = vivoPkg) is UninstallAttemptDecision.Block)
    }

    @Test
    fun `holding neighbor quote_app in q_hold_popup allows cleanly without false positive`() {
        val root = parseFixture("q_hold_popup.xml")
        val fgSlot = LauncherBounds(539, 161, 792, 442)

        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(root, fgSlot, launcherPkg = vivoPkg)
        )
        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(root, fgSlot, launcherPkg = null)
        )
    }

    @Test
    fun `holding neighbor Scrpy Phone Agent in col2_popup allows cleanly without false positive`() {
        val root = parseFixture("col2_popup.xml")
        val fgSlot = LauncherBounds(539, 161, 792, 442)

        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(root, fgSlot, launcherPkg = vivoPkg)
        )
        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(root, fgSlot, launcherPkg = null)
        )
    }

    @Test
    fun `col1_row2_popup blocks when FocusGuard holds col1 row2 and allows when FocusGuard is elsewhere`() {
        val root = parseFixture("col1_row2_popup.xml")
        val col1Row2Slot = LauncherBounds(33, 439, 286, 720)
        assertTrue(evaluateHoldAttempt(root, col1Row2Slot, launcherPkg = vivoPkg) is UninstallAttemptDecision.Block)
        assertTrue(evaluateHoldAttempt(root, col1Row2Slot, launcherPkg = null) is UninstallAttemptDecision.Block)

        // When FocusGuard sits at Col 2 Row 2 while Col 1 Row 2 is held -> must Allow
        val col2Row2Fg = LauncherBounds(286, 439, 539, 720)
        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(root, col2Row2Fg, launcherPkg = vivoPkg)
        )
        // When FocusGuard sits at Col 1 Row 1 while Col 1 Row 2 is held -> must Allow
        val col1Row1Fg = LauncherBounds(33, 161, 286, 442)
        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(root, col1Row1Fg, launcherPkg = vivoPkg)
        )
    }

    @Test
    fun `different pages with stale or different-column FocusGuard slot do not false trigger`() {
        val page3QuoteHold = stripNodeByText(parseFixture("q_hold_popup.xml"), "FocusGuard")
        val page1Col1Row2Slot = LauncherBounds(33, 439, 286, 720)

        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(page3QuoteHold, page1Col1Row2Slot, fresh = true, launcherPkg = vivoPkg)
        )
        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(page3QuoteHold, LauncherBounds(539, 161, 792, 442), fresh = false, launcherPkg = vivoPkg)
        )
    }

    @Test
    fun `plain reorder drag on Vivo without uninstall drop target allows cleanly`() {
        val dragRoot = parseFixture("v_drag_bar.xml")
        assertNotNull(dragRoot)
        assertTrue(LauncherPopupNodeMatcher.hasActiveDragIndicators(dragRoot))
        assertFalse(LauncherPopupNodeMatcher.hasRealDragUninstallTarget("android.widget.FrameLayout", dragRoot))

        // FocusGuard also shifted right during reorder drag; slot vacancy must stay false
        assertTrue(
            LauncherPopupNodeMatcher.isFocusGuardPresentElsewhere(
                root = dragRoot,
                slot = LauncherBounds(539, 161, 792, 442),
                density = vivoDensity
            )
        )
    }

    @Test
    fun `real uninstall drop target blocks for FocusGuard and allows for another app`() {
        val dropRoot = LauncherNodeSnapshot(
            bounds = LauncherBounds(0, 0, screenW, screenH),
            children = listOf(
                LauncherNodeSnapshot(
                    viewId = "com.android.launcher3:id/delete_target_text",
                    text = "Uninstall",
                    bounds = LauncherBounds(320, 48, 760, 168)
                ),
                LauncherNodeSnapshot(
                    text = "Chrome",
                    bounds = LauncherBounds(33, 161, 286, 442)
                )
            )
        )
        assertTrue(LauncherPopupNodeMatcher.hasRealDragUninstallTarget("android.widget.FrameLayout", dropRoot))
    }

    @Test
    fun `protection OFF and expired timed lock allow even on FocusGuard hold`() {
        val root = parseFixture("fg_try.xml")
        val fgSlot = LauncherBounds(539, 161, 792, 442)

        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(root, fgSlot, enabled = false, expired = false)
        )
        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(root, fgSlot, enabled = true, expired = true)
        )
        assertEquals(
            UninstallAttemptDecision.Allow,
            evaluateHoldAttempt(root, fgSlot, enabled = true, expired = false, adminActive = false)
        )
    }
}
