package com.focusguard.app.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class FocusSpacing(
    val xxs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val sectionGap: Dp = 14.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val xxxl: Dp = 32.dp
)

@Immutable
data class FocusRadii(
    val sm: Dp = 8.dp,
    val tile: Dp = 12.dp,
    val card: Dp = 16.dp,
    val heroCard: Dp = 20.dp,
    val dialog: Dp = 24.dp,
    val pill: Dp = 999.dp
)

@Immutable
data class FocusSizes(
    val borderHairline: Dp = 1.dp,
    val borderMedium: Dp = 1.5.dp,
    val touchTargetMin: Dp = 48.dp,
    val rowCompact: Dp = 56.dp,
    val rowSingle: Dp = 68.dp,
    val rowTwoLine: Dp = 88.dp,
    val iconSm: Dp = 18.dp,
    val iconMd: Dp = 22.dp,
    val iconLg: Dp = 26.dp,
    val switchWidth: Dp = 50.dp,
    val switchHeight: Dp = 28.dp,
    val breathRing: Dp = 160.dp
)

val LocalFocusSpacing = staticCompositionLocalOf { FocusSpacing() }
val LocalFocusRadii = staticCompositionLocalOf { FocusRadii() }
val LocalFocusSizes = staticCompositionLocalOf { FocusSizes() }
