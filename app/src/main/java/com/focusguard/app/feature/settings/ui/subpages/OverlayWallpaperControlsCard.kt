package com.focusguard.app.feature.settings.ui.subpages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.overlay.standard.OVERLAY_PRESETS
import kotlin.math.roundToInt

@Composable
fun OverlayWallpaperControlsCard(
    hasCustomWallpaper: Boolean,
    presetId: Int,
    dimAlpha: Float,
    wallpaperError: String?,
    onDismissError: () -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSelectPreset: (Int) -> Unit,
    onDimAlphaChange: (Float) -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing

    Surface(
        shape = RoundedCornerShape(r.card),
        color = c.surface1,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            Text(
                text = stringResource(R.string.overlay_wallpaper_title),
                color = c.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (!wallpaperError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(r.tile),
                    color = c.dangerSoft,
                    border = BorderStroke(1.dp, c.danger.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = wallpaperError,
                            color = c.danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                painter = painterResource(id = FgIcons.Close),
                                contentDescription = stringResource(R.string.common_dismiss),
                                tint = c.danger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPickImage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.accentSoft,
                        contentColor = c.accent
                    ),
                    shape = RoundedCornerShape(r.tile),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = FgIcons.Image),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (hasCustomWallpaper) R.string.overlay_wallpaper_change
                            else R.string.overlay_wallpaper_choose
                        ),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (hasCustomWallpaper) {
                    Button(
                        onClick = onRemoveImage,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.dangerSoft,
                            contentColor = c.danger
                        ),
                        shape = RoundedCornerShape(r.tile),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = FgIcons.Delete),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.overlay_wallpaper_remove),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.overlay_presets_label),
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OVERLAY_PRESETS.forEach { preset ->
                        val isSelected = !hasCustomWallpaper && presetId == preset.id
                        val isAdaptive = preset.id == 0
                        val chipColors = if (isAdaptive) listOf(c.background, c.surface2, c.background) else preset.gradient
                        val chipTextColor = if (isAdaptive) c.textPrimary else Color.White
                        Surface(
                            shape = RoundedCornerShape(r.pill),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) c.accent else c.borderSubtle
                            ),
                            modifier = Modifier.clickable {
                                if (hasCustomWallpaper) onRemoveImage()
                                onSelectPreset(preset.id)
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Brush.horizontalGradient(chipColors))
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = preset.name,
                                    color = chipTextColor,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.overlay_scrim_label),
                        color = c.textSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${(dimAlpha * 100).roundToInt()}%",
                        color = c.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = dimAlpha,
                    onValueChange = onDimAlphaChange,
                    valueRange = 0.10f..0.95f,
                    colors = SliderDefaults.colors(
                        thumbColor = c.accent,
                        activeTrackColor = c.accent
                    )
                )
            }
        }
    }
}
