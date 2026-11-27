package com.focusguard.app.service.handlers

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherPopupAnchorPolicyTest {

    @Test
    fun `matches measured Vivo popup aligned to icon left edge`() {
        assertTrue(
            LauncherPopupAnchorPolicy.matches(
                popupLeft = 85,
                popupTop = 649,
                popupRight = 696,
                popupBottom = 978,
                iconLeft = 33,
                iconTop = 995,
                iconRight = 286,
                iconBottom = 1276
            )
        )
    }

    @Test
    fun `preserves the previously measured right-edge alignment`() {
        assertTrue(
            LauncherPopupAnchorPolicy.matches(
                popupLeft = 0,
                popupTop = 649,
                popupRight = 235,
                popupBottom = 978,
                iconLeft = 33,
                iconTop = 995,
                iconRight = 286,
                iconBottom = 1276
            )
        )
    }

    @Test
    fun `matches settled Vivo popup overlapping icon label area by -83px`() {
        // Real fg_try.xml measurement: FocusGuard [539,161][792,442], popup [129,359][740,688]
        assertTrue(
            LauncherPopupAnchorPolicy.matches(
                popupLeft = 129,
                popupTop = 359,
                popupRight = 740,
                popupBottom = 688,
                iconLeft = 539,
                iconTop = 161,
                iconRight = 792,
                iconBottom = 442
            )
        )
    }

    @Test
    fun `scales cleanly across densities using icon-size ratios without pixel constants`() {
        // Double-resolution scaling of col1_row2_popup.xml: icon [33,439][286,720], popup [85,637][696,1342]
        assertTrue(
            LauncherPopupAnchorPolicy.matches(
                popupLeft = 170,
                popupTop = 1274,
                popupRight = 1392,
                popupBottom = 2684,
                iconLeft = 66,
                iconTop = 878,
                iconRight = 572,
                iconBottom = 1440
            )
        )
    }

    @Test
    fun `rejects popup without measured horizontal alignment`() {
        assertFalse(
            LauncherPopupAnchorPolicy.matches(
                popupLeft = 500,
                popupTop = 649,
                popupRight = 900,
                popupBottom = 978,
                iconLeft = 33,
                iconTop = 995,
                iconRight = 286,
                iconBottom = 1276
            )
        )
    }

    @Test
    fun `rejects popup without measured vertical alignment`() {
        assertFalse(
            LauncherPopupAnchorPolicy.matches(
                popupLeft = 85,
                popupTop = 500,
                popupRight = 696,
                popupBottom = 800,
                iconLeft = 33,
                iconTop = 995,
                iconRight = 286,
                iconBottom = 1276
            )
        )
    }
}
