package com.focusguard.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.designsystem.components.FocusSplashVariant
import com.focusguard.app.core.designsystem.components.FocusSplashVisualContent
import com.focusguard.app.core.designsystem.components.dial.FocusDial
import com.focusguard.app.core.designsystem.components.dial.FocusDialFineTuneDialog
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.*
import com.focusguard.app.domain.model.ThemeMode
import com.focusguard.app.ui.challenge.TypingChallengePreview
import kotlin.math.max
import kotlin.math.min

/**
 * Debug-only design token and surface verification gallery (`src/debug/`).
 * Excluded from release builds automatically.
 */
class DesignGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var previewMode by remember { mutableStateOf(ThemeMode.SYSTEM) }
            FocusGuardTheme(themeMode = previewMode) {
                DesignGalleryContent(
                    previewMode = previewMode,
                    onSelectPreviewMode = { previewMode = it }
                )
            }
        }
    }
}

@Composable
private fun DesignGalleryContent(
    previewMode: ThemeMode,
    onSelectPreviewMode: (ThemeMode) -> Unit
) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    var dialMinutes by remember { mutableIntStateOf(25) }
    var showFineTune by remember { mutableStateOf(false) }

    if (showFineTune) {
        FocusDialFineTuneDialog(
            initialMinutes = dialMinutes,
            onConfirm = { dialMinutes = it; showFineTune = false },
            onDismiss = { showFineTune = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(sp.lg),
        verticalArrangement = Arrangement.spacedBy(sp.sectionGap)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text("FocusGuard Design System", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            Text("System / Light / True Black · OFL Bundled Type", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        }

        TypingChallengePreview()

        SectionCard(title = "Theme Preview Switch") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == previewMode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPreviewMode(mode) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }

        SectionCard(title = "Tactile FocusDial Preview") {
            FocusDial(
                totalMinutes = dialMinutes,
                onMinutesChange = { dialMinutes = it },
                onOpenStepper = { showFineTune = true },
                modifier = Modifier.fillMaxWidth()
            )
        }

        SectionCard(title = "Branded Splash Variants (3)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                FocusSplashVariant.entries.forEach { variant ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FocusSplashVisualContent(variant = variant, progress = 1f, badgeSize = 72.dp, showWordmark = false)
                        Text(variant.name.lowercase().replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                    }
                }
            }
        }

        SectionCard(title = "Surfaces & Borders") {
            SwatchRow("background", c.background, c.textPrimary, c.background)
            SwatchRow("surface1 (Cards)", c.surface1, c.textPrimary, c.background)
            SwatchRow("surface2 (Elevated)", c.surface2, c.textPrimary, c.background)
            SwatchRow("surface3 (Pressed/Chips)", c.surface3, c.textPrimary, c.background)
        }

        SectionCard(title = "Text & Semantic Accents (WCAG AA >= 4.5:1)") {
            SwatchRow("textPrimary on surface1", c.surface1, c.textPrimary, c.surface1)
            SwatchRow("textSecondary on surface1", c.surface1, c.textSecondary, c.surface1)
            SwatchRow("textMuted on surface1", c.surface1, c.textMuted, c.surface1)
            SwatchRow("accent / onAccent", c.accent, c.onAccent, c.accent)
            SwatchRow("success / onSuccess", c.success, c.onSuccess, c.success)
            SwatchRow("warning / onWarning", c.warning, c.onWarning, c.warning)
            SwatchRow("dangerFill / onDanger", c.dangerFill, c.onDanger, c.dangerFill)
        }

        SectionCard(title = "Typography & Tabular Numerals") {
            Text("01:25:00", style = FocusTimeDisplayStyle, color = c.textPrimary)
            Text("14d streak · 45 min focus", style = FocusTimeMediumStyle, color = c.accent)
            Text("Headline Large", style = MaterialTheme.typography.headlineLarge, color = c.textPrimary)
            Text("Title Medium · Grouped Row Title", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Text("Body Medium · Subtitle & Rationale", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            Text("Label Small · Section Meta", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        }

        SectionCard(title = "Custom FgIcons Sheet (${FgIcons.catalog.size} vectors · Active Theme)") {
            IconSheetGrid(palette = c)
        }

        val alternatePalette = if (c.isDark) FocusLightColors else FocusObsidianColors
        SectionCard(
            title = if (c.isDark) "Custom FgIcons Sheet (Light Preview)" else "Custom FgIcons Sheet (True Black Preview)"
        ) {
            IconSheetGrid(palette = alternatePalette)
        }
    }
}

@Composable
private fun IconSheetGrid(palette: FocusColors) {
    val rows = FgIcons.catalog.chunked(4)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.background,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowItems.forEach { (name, resId) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surface1)
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = resId),
                                contentDescription = name,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = name,
                                color = palette.textSecondary,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    Surface(
        shape = RoundedCornerShape(r.card),
        color = c.surface1,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(sp.lg), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
            content()
        }
    }
}

@Composable
private fun SwatchRow(label: String, fill: Color, fg: Color, bgRef: Color) {
    val sp = FocusTheme.spacing
    val cr = wcagContrast(fg, bgRef)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(fill)
            .padding(horizontal = sp.md, vertical = sp.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = fg, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        Text(String.format("%.2f:1", cr), color = fg, style = FocusTimeMediumStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize))
    }
}

private fun wcagContrast(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    return ((max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f))
}
