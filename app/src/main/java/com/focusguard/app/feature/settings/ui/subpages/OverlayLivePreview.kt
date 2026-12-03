package com.focusguard.app.feature.settings.ui.subpages

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusObsidianColors
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.designsystem.theme.LocalFocusColors
import com.focusguard.app.domain.model.OverlayAppearance
import com.focusguard.app.overlay.standard.OVERLAY_PRESETS

@Composable
fun OverlayLivePreview(
    appearance: OverlayAppearance,
    wallpaperBitmap: Bitmap?,
    countdownSeconds: Int,
    modifier: Modifier = Modifier
) {
    val hasBitmap = wallpaperBitmap != null && !wallpaperBitmap.isRecycled
    val imageBitmap = remember(wallpaperBitmap) {
        if (wallpaperBitmap != null && !wallpaperBitmap.isRecycled) wallpaperBitmap.asImageBitmap() else null
    }
    val useDarkPhotoSurface = hasBitmap || appearance.presetId != 0
    val previewColors = if (useDarkPhotoSurface) FocusObsidianColors else FocusTheme.colors
    val preset = OVERLAY_PRESETS.getOrElse(appearance.presetId) { OVERLAY_PRESETS[0] }
    val r = FocusTheme.radii

    CompositionLocalProvider(LocalFocusColors provides previewColors) {
        val c = FocusTheme.colors
        Surface(
            shape = RoundedCornerShape(r.card),
            border = BorderStroke(1.dp, c.borderStrong),
            modifier = modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(r.card))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = stringResource(R.string.overlay_preview_wallpaper_desc),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (appearance.presetId == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(c.background, c.surface1, c.background)))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(preset.gradient))
                    )
                }

                if (useDarkPhotoSurface) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = appearance.dimAlpha * 0.7f),
                                        Color.Black.copy(alpha = appearance.dimAlpha),
                                        Color.Black.copy(alpha = appearance.dimAlpha * 0.9f)
                                    )
                                )
                            )
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Minimal Icon + App Indicator Pill (always shown even if text is hidden)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.accent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, c.accent.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = FgIcons.Shield),
                                contentDescription = null,
                                tint = c.accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(R.string.overlay_preview_badge),
                                color = c.accent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (appearance.dailyQuotesEnabled) {
                        Text(
                            text = stringResource(R.string.overlay_quote_preview_sample),
                            color = c.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    } else {
                        // Mini countdown ring
                        Surface(
                            shape = CircleShape,
                            color = c.surface2.copy(alpha = 0.7f),
                            border = BorderStroke(1.5.dp, c.accent),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${countdownSeconds}s",
                                    color = c.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (appearance.showMessage) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.block_title_preview),
                                color = c.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.overlay_preview_sample_summary),
                                color = c.textSecondary,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (appearance.showDetails) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.block_why_seeing_this),
                                color = c.textMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        val quote = appearance.sanitizedCustomMessage()
                        if (!quote.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = quote,
                                color = c.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (appearance.dailyQuotesEnabled) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = FgIcons.Bookmark),
                            contentDescription = stringResource(R.string.overlay_quote_save),
                            tint = c.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.overlay_quote_save),
                            color = c.textMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
