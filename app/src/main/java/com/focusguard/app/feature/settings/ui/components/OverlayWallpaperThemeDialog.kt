package com.focusguard.app.feature.settings.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.designsystem.theme.*
import com.focusguard.app.feature.settings.ui.SettingsUiState
import com.focusguard.app.overlay.standard.OVERLAY_PRESETS

@Composable
fun OverlayWallpaperThemeDialog(
    uiState: SettingsUiState,
    onSetPreset: (Int) -> Unit,
    onPickGallery: () -> Unit,
    onClearWallpaper: () -> Unit,
    onSetDimAlpha: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Wallpaper & Scrim Darkness", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Background Theme", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OVERLAY_PRESETS.forEach { preset ->
                        val isSelected = !uiState.hasCustomWallpaper && uiState.overlayPresetId == preset.id
                        val isAdaptive = preset.id == 0
                        val chipColors = if (isAdaptive) listOf(c.background, c.surface1, c.background) else preset.gradient
                        val chipTextColor = if (isAdaptive) c.textPrimary else Color.White
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) c.accentSoft else c.surface2,
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) c.accent else c.borderSubtle),
                            modifier = Modifier.clickable { onSetPreset(preset.id) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Brush.horizontalGradient(chipColors))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPickGallery,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accentSoft, contentColor = c.accent),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(painter = painterResource(id = FgIcons.Image), contentDescription = null, modifier = Modifier.size(15.dp), tint = c.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("Custom Photo", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    if (uiState.hasCustomWallpaper) {
                        Button(
                            onClick = onClearWallpaper,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = c.dangerSoft, contentColor = c.danger),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(painter = painterResource(id = FgIcons.Delete), contentDescription = null, modifier = Modifier.size(15.dp), tint = c.danger)
                            Spacer(Modifier.width(6.dp))
                            Text("Reset Preset", color = c.danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Dim Darkness (Scrim)", color = c.textSecondary, fontSize = 12.sp)
                        Text("${(uiState.overlayDimAlpha * 100).toInt()}%", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = uiState.overlayDimAlpha,
                        onValueChange = onSetDimAlpha,
                        valueRange = 0.1f..0.95f,
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.surface2
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = c.accent, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = c.surface1,
        shape = RoundedCornerShape(18.dp)
    )
}
