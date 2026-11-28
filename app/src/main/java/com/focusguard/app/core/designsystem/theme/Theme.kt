package com.focusguard.app.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// App-wide semantic color bindings backed by FocusGuard's obsidian token palette.
val Forest950    = FocusObsidianColors.background
val Forest900    = FocusObsidianColors.surface1
val Forest800    = FocusObsidianColors.surface1
val Forest700    = FocusObsidianColors.surface2
val Emerald500   = FocusObsidianColors.accent
val Emerald400   = FocusObsidianColors.accent
val Emerald600   = Color(0xFF1D9EC0)
val Amber400     = FocusObsidianColors.warning
val Amber300     = Color(0xFFFCD34D)
val Rose400      = FocusObsidianColors.danger
val Success      = FocusObsidianColors.success
val White90      = FocusObsidianColors.textPrimary
val White60      = FocusObsidianColors.textSecondary
val White40      = FocusObsidianColors.textMuted
val ForestBorder = FocusObsidianColors.borderSubtle

val SupportSurface       = FocusObsidianColors.surface1
val SupportSurfaceRaised = FocusObsidianColors.surface2
val SupportBorder        = FocusObsidianColors.borderStrong
val SupportAccent        = FocusObsidianColors.accent
val SupportMuted         = FocusObsidianColors.textMuted

// Legacy aliases mapped directly to FocusGuard dark tokens so no green leaks remain
val Navy950   = Forest950
val Navy900   = Forest950
val Navy800   = Forest800
val Navy700   = Forest700
val Indigo400 = Emerald500
val Indigo300 = Emerald400

val InterFontFamily = FocusSansFontFamily

fun focusDarkColorScheme(colors: FocusColors = FocusObsidianColors) = darkColorScheme(
    primary              = colors.accent,
    onPrimary            = colors.onAccent,
    primaryContainer     = colors.accentSoft,
    onPrimaryContainer   = colors.accent,
    secondary            = colors.warning,
    onSecondary          = colors.onWarning,
    secondaryContainer   = colors.warningSoft,
    onSecondaryContainer = colors.warning,
    tertiary             = colors.success,
    onTertiary           = colors.onSuccess,
    background           = colors.background,
    onBackground         = colors.textPrimary,
    surface              = colors.surface1,
    onSurface            = colors.textPrimary,
    surfaceVariant       = colors.surface2,
    onSurfaceVariant     = colors.textSecondary,
    outline              = colors.borderSubtle,
    outlineVariant       = colors.divider,
    error                = colors.danger,
    onError              = colors.onDanger,
    errorContainer       = colors.dangerSoft,
    onErrorContainer     = colors.danger
)

val FocusGuardDarkColors = focusDarkColorScheme(FocusObsidianColors)

object FocusTheme {
    val colors: FocusColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFocusColors.current

    val dial: DialColors
        @Composable
        @ReadOnlyComposable
        get() = LocalDialColors.current

    val spacing: FocusSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalFocusSpacing.current

    val radii: FocusRadii
        @Composable
        @ReadOnlyComposable
        get() = LocalFocusRadii.current

    val sizes: FocusSizes
        @Composable
        @ReadOnlyComposable
        get() = LocalFocusSizes.current
}

@Composable
fun FocusGuardTheme(
    amoledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (amoledBlack) FocusAmoledColors else FocusObsidianColors
    val dialPalette = dialColorsFor(palette)
    CompositionLocalProvider(
        LocalFocusColors provides palette,
        LocalDialColors provides dialPalette,
        LocalFocusSpacing provides FocusSpacing(),
        LocalFocusRadii provides FocusRadii(),
        LocalFocusSizes provides FocusSizes()
    ) {
        MaterialTheme(
            colorScheme = focusDarkColorScheme(palette),
            typography = FocusGuardTypography,
            content = content
        )
    }
}

val MaterialTheme.successColor: Color
    @Composable get() = FocusTheme.colors.success
