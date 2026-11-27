package com.focusguard.app.service.handlers

import kotlin.math.abs

/**
 * Per-launcher spatial profile expressed purely as ratios of the measured icon slot size
 * (never device-specific pixel constants).
 */
internal data class LauncherPopupProfile(
    val edgeInsetWidthRatio: Float,
    val edgeToleranceWidthRatio: Float,
    val minVerticalGapHeightRatio: Float,
    val maxVerticalGapHeightRatio: Float,
    val vacatesHeldIcon: Boolean
)

internal object LauncherPopupAnchorPolicy {

    /**
     * Measured Vivo / iQOO launcher (`com.android.launcher3` / `com.bbk.launcher2`) popup anchor ratios:
     * - Horizontal inset is ~20% of the icon slot width (~52/253 on 1080p) ± 12%.
     * - Vertical placement ranges from overlapping the lower ~45% of the icon cell (-0.30 measured
     *   in fg_try / col1_row2 / col2_popup) up to +25% of icon height above/below the icon.
     */
    val VIVO_PROFILE = LauncherPopupProfile(
        edgeInsetWidthRatio = 0.20f,
        edgeToleranceWidthRatio = 0.12f,
        minVerticalGapHeightRatio = -0.45f,
        maxVerticalGapHeightRatio = 0.25f,
        vacatesHeldIcon = true
    )

    private val VIVO_LAUNCHER_PACKAGES = setOf(
        "com.android.launcher3",
        "com.bbk.launcher2"
    )

    fun profileForPackage(launcherPackage: String?): LauncherPopupProfile? {
        val pkg = launcherPackage?.trim()?.lowercase().orEmpty()
        return if (pkg in VIVO_LAUNCHER_PACKAGES) VIVO_PROFILE else null
    }

    fun matches(
        popupLeft: Int,
        popupTop: Int,
        popupRight: Int,
        popupBottom: Int,
        iconLeft: Int,
        iconTop: Int,
        iconRight: Int,
        iconBottom: Int,
        profile: LauncherPopupProfile = VIVO_PROFILE
    ): Boolean {
        val iconWidth = iconRight - iconLeft
        val iconHeight = iconBottom - iconTop
        if (iconWidth <= 0 || iconHeight <= 0) return false
        if (popupRight <= popupLeft || popupBottom <= popupTop) return false

        val expectedInset = iconWidth * profile.edgeInsetWidthRatio
        val edgeTolerance = iconWidth * profile.edgeToleranceWidthRatio

        val rightAligned = abs(popupRight - (iconRight - expectedInset)) <= edgeTolerance
        val leftAligned = abs(popupLeft - (iconLeft + expectedInset)) <= edgeTolerance
        if (!rightAligned && !leftAligned) return false

        val gapAbove = iconTop - popupBottom
        val gapBelow = popupTop - iconBottom
        val minGap = iconHeight * profile.minVerticalGapHeightRatio
        val maxGap = iconHeight * profile.maxVerticalGapHeightRatio

        val opensAbove = gapAbove.toFloat() in minGap..maxGap
        val opensBelow = gapBelow.toFloat() in minGap..maxGap
        return opensAbove || opensBelow
    }

    fun isSeedConsistentWithSlot(seedX: Int, seedY: Int, iconLeft: Int, iconTop: Int, iconRight: Int, iconBottom: Int): Boolean {
        val w = iconRight - iconLeft
        val h = iconBottom - iconTop
        val hMargin = (w * 0.12f).toInt()
        val vTopMargin = (h * 1.40f).toInt()
        val vBottomMargin = (h * 0.65f).toInt()
        return seedX in (iconLeft - hMargin)..(iconRight + hMargin) &&
            seedY in (iconTop - vTopMargin)..(iconBottom + vBottomMargin)
    }
}
