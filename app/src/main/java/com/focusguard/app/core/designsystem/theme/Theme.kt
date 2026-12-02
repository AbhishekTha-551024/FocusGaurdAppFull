package com.focusguard.app.core.designsystem.theme

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.focusguard.app.core.datastore.DirectBootStorage
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.domain.model.ThemeMode

// Legacy compatibility bindings backed by FocusObsidianColors (migrating call sites to FocusTheme.colors)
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

val Navy950   = Forest950
val Navy900   = Forest950
val Navy800   = Forest800
val Navy700   = Forest700
val Indigo400 = Emerald500
val Indigo300 = Emerald400

val InterFontFamily = FocusSansFontFamily

val LocalThemeMode = staticCompositionLocalOf<ThemeMode?> { null }

/**
 * Reads the persisted ThemeMode synchronously from focusguard_sync_cache (matching PreferencesCore)
 * so first-frame Activity, Service overlays, and kiosk screens paint with zero flash.
 */
object ThemeModeSync {
    private const val PREF_FILE = "focusguard_sync_cache"
    private const val KEY_THEME_MODE = "theme_mode"

    fun readSync(context: Context): ThemeMode {
        if (!DirectBootStorage.isUserUnlocked(context)) return ThemeMode.SYSTEM
        val raw = runCatching {
            context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
                .getString(KEY_THEME_MODE, null)
        }.getOrNull()
        return ThemeMode.fromStorageKey(raw)
    }
}

fun focusDarkColorScheme(colors: FocusColors = FocusObsidianColors) = darkColorScheme(
    primary              = colors.accent,
    onPrimary            = colors.onAccent,
    primaryContainer     = colors.accentSoft,
    onPrimaryContainer   = colors.accent,
    secondary            = colors.accent,
    onSecondary          = colors.onAccent,
    secondaryContainer   = colors.accentSoft,
    onSecondaryContainer = colors.accent,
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

fun focusLightColorScheme(colors: FocusColors = FocusLightColors) = lightColorScheme(
    primary              = colors.accent,
    onPrimary            = colors.onAccent,
    primaryContainer     = colors.accentSoft,
    onPrimaryContainer   = colors.accent,
    secondary            = colors.accent,
    onSecondary          = colors.onAccent,
    secondaryContainer   = colors.accentSoft,
    onSecondaryContainer = colors.accent,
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
    themeMode: ThemeMode? = null,
    content: @Composable () -> Unit
) {
    val inheritedMode = LocalThemeMode.current
    // Nested screens with no explicit override reuse the active theme tree directly to avoid redundant animations.
    if (themeMode == null && inheritedMode != null) {
        content()
        return
    }

    val context = LocalContext.current
    val effectiveMode = themeMode ?: remember(context) { ThemeModeSync.readSync(context) }
    val isDark = effectiveMode.resolveIsDark(isSystemInDarkTheme())
    val target = if (isDark) FocusObsidianColors else FocusLightColors
    val reducedMotion = rememberReducedMotion()
    val animated = rememberAnimatedFocusColors(target = target, instant = reducedMotion)
    val dialPalette = dialColorsFor(animated)
    val materialScheme = if (isDark) focusDarkColorScheme(animated) else focusLightColorScheme(animated)

    CompositionLocalProvider(
        LocalThemeMode provides effectiveMode,
        LocalFocusColors provides animated,
        LocalDialColors provides dialPalette,
        LocalFocusSpacing provides FocusSpacing(),
        LocalFocusRadii provides FocusRadii(),
        LocalFocusSizes provides FocusSizes()
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = FocusGuardTypography,
            content = content
        )
    }
}

@Composable
private fun rememberAnimatedFocusColors(target: FocusColors, instant: Boolean): FocusColors {
    val spec = if (instant) snap<Color>() else tween<Color>(durationMillis = FocusMotion.MEDIUM_MS)
    val bg by animateColorAsState(target.background, spec, label = "themeBg")
    val s1 by animateColorAsState(target.surface1, spec, label = "themeS1")
    val s2 by animateColorAsState(target.surface2, spec, label = "themeS2")
    val s3 by animateColorAsState(target.surface3, spec, label = "themeS3")
    val bs by animateColorAsState(target.borderSubtle, spec, label = "themeBs")
    val bstr by animateColorAsState(target.borderStrong, spec, label = "themeBstr")
    val div by animateColorAsState(target.divider, spec, label = "themeDiv")
    val tp by animateColorAsState(target.textPrimary, spec, label = "themeTp")
    val ts by animateColorAsState(target.textSecondary, spec, label = "themeTs")
    val tm by animateColorAsState(target.textMuted, spec, label = "themeTm")
    val td by animateColorAsState(target.textDisabled, spec, label = "themeTd")
    val acc by animateColorAsState(target.accent, spec, label = "themeAcc")
    val onAcc by animateColorAsState(target.onAccent, spec, label = "themeOnAcc")
    val accSoft by animateColorAsState(target.accentSoft, spec, label = "themeAccSoft")
    val accBorder by animateColorAsState(target.accentBorder, spec, label = "themeAccBorder")
    val suc by animateColorAsState(target.success, spec, label = "themeSuc")
    val onSuc by animateColorAsState(target.onSuccess, spec, label = "themeOnSuc")
    val sucSoft by animateColorAsState(target.successSoft, spec, label = "themeSucSoft")
    val warn by animateColorAsState(target.warning, spec, label = "themeWarn")
    val onWarn by animateColorAsState(target.onWarning, spec, label = "themeOnWarn")
    val warnSoft by animateColorAsState(target.warningSoft, spec, label = "themeWarnSoft")
    val dng by animateColorAsState(target.danger, spec, label = "themeDng")
    val onDng by animateColorAsState(target.onDanger, spec, label = "themeOnDng")
    val dngSoft by animateColorAsState(target.dangerSoft, spec, label = "themeDngSoft")
    val dngFill by animateColorAsState(target.dangerFill, spec, label = "themeDngFill")
    val swOff by animateColorAsState(target.switchTrackOff, spec, label = "themeSwOff")
    val swThumb by animateColorAsState(target.switchThumb, spec, label = "themeSwThumb")

    return FocusColors(
        background = bg, surface1 = s1, surface2 = s2, surface3 = s3,
        borderSubtle = bs, borderStrong = bstr, divider = div,
        textPrimary = tp, textSecondary = ts, textMuted = tm, textDisabled = td,
        accent = acc, onAccent = onAcc, accentSoft = accSoft, accentBorder = accBorder,
        success = suc, onSuccess = onSuc, successSoft = sucSoft,
        warning = warn, onWarning = onWarn, warningSoft = warnSoft,
        danger = dng, onDanger = onDng, dangerSoft = dngSoft, dangerFill = dngFill,
        switchTrackOff = swOff, switchThumb = swThumb, isDark = target.isDark
    )
}

val MaterialTheme.successColor: Color
    @Composable get() = FocusTheme.colors.success
