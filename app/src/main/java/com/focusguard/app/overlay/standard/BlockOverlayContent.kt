package com.focusguard.app.overlay.standard

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusObsidianColors
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.designsystem.theme.LocalFocusColors
import com.focusguard.app.domain.model.BlockPrimaryAction
import com.focusguard.app.overlay.manager.ActiveBlockOverlayState

private val COMPACT_SHIELD_HEIGHT: Dp = 520.dp

@Composable
fun BlockOverlayContent(
    activeState: ActiveBlockOverlayState,
    wallpaperBitmap: Bitmap? = null,
    presetId: Int = 0,
    dimAlpha: Float = 0.55f,
    onToggleQuoteBookmark: (String) -> Unit = {},
    onDismiss: () -> Unit = {}
) {
    val request = activeState.request
    val model = activeState.model
    val durationSeconds = request.durationSeconds
    val holdUntilForegroundChanges = request.holdUntilForegroundChanges
    val customMessage = request.customMessage

    val secondsLeft = remember(activeState.revision) { mutableIntStateOf(durationSeconds) }
    val isTimeUp = remember(activeState.revision) { mutableStateOf(durationSeconds <= 0) }
    val animatedProgress = remember(activeState.revision) { Animatable(1.0f) }

    LaunchedEffect(activeState.revision, durationSeconds) {
        if (durationSeconds > 0) {
            animatedProgress.snapTo(1.0f)
            animatedProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = durationSeconds * 1000,
                    easing = LinearEasing
                )
            )
        } else {
            animatedProgress.snapTo(0f)
        }
    }

    LaunchedEffect(activeState.revision, durationSeconds, holdUntilForegroundChanges) {
        if (durationSeconds > 0) {
            for (sec in durationSeconds downTo 1) {
                secondsLeft.intValue = sec
                kotlinx.coroutines.delay(1000L)
            }
        }
        secondsLeft.intValue = 0
        isTimeUp.value = true
        if (!holdUntilForegroundChanges) {
            kotlinx.coroutines.delay(600L)
            onDismiss()
        }
    }

    val rememberedWallpaper = remember(wallpaperBitmap) {
        if (wallpaperBitmap != null && !wallpaperBitmap.isRecycled) wallpaperBitmap.asImageBitmap() else null
    }
    val useDarkPhotoSurface = rememberedWallpaper != null || presetId != 0
    val overlayColors = if (useDarkPhotoSurface) FocusObsidianColors else FocusTheme.colors

    CompositionLocalProvider(LocalFocusColors provides overlayColors) {
        val c = FocusTheme.colors
        val accentColor = resolveAccentColor(model.severity)
        val icon = resolveSeverityIcon(request.reason)
        val preset = OVERLAY_PRESETS.getOrElse(presetId) { OVERLAY_PRESETS[0] }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
        ) {
            if (rememberedWallpaper != null) {
                Image(
                    bitmap = rememberedWallpaper,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (presetId == 0) {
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
                                    Color.Black.copy(alpha = dimAlpha * 0.7f),
                                    Color.Black.copy(alpha = dimAlpha),
                                    Color.Black.copy(alpha = dimAlpha * 0.9f)
                                )
                            )
                        )
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val compact = maxHeight < COMPACT_SHIELD_HEIGHT
                val isQuoteMode = model.appearance.dailyQuotesEnabled && model.appearance.dailyQuote != null
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight)
                        .padding(
                            start = if (compact) 20.dp else 28.dp,
                            end = if (compact) 20.dp else 28.dp,
                            top = if (compact) 16.dp else 40.dp,
                            bottom = if (isQuoteMode) 76.dp else if (compact) 16.dp else 40.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    BlockOverlayCenter(
                        revision = activeState.revision,
                        model = model,
                        accentColor = accentColor,
                        icon = icon,
                        secondsLeft = secondsLeft.intValue,
                        progressProvider = { animatedProgress.value },
                        compact = compact
                    )

                    Spacer(Modifier.height(if (compact) 14.dp else 24.dp))

                    val primaryLabel = when {
                        !isTimeUp.value -> stringResource(R.string.block_action_wait_seconds, secondsLeft.intValue)
                        holdUntilForegroundChanges || model.primaryAction == BlockPrimaryAction.LEAVE_APP ->
                            stringResource(R.string.block_action_leave_app)
                        else -> stringResource(R.string.block_action_close_overlay)
                    }

                    BlockExitButton(
                        enabled = isTimeUp.value,
                        label = primaryLabel,
                        accentColor = accentColor,
                        onClick = onDismiss
                    )

                    val resolvedCustomMessage = model.appearance.sanitizedCustomMessage() ?: customMessage
                    if (!isQuoteMode && !compact && !resolvedCustomMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 20.dp)
                        ) {
                            BreathingDots(accentColor = accentColor)
                            Text(
                                text = resolvedCustomMessage,
                                color = c.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }

                val quote = model.appearance.dailyQuote
                if (model.appearance.dailyQuotesEnabled && quote != null) {
                    val saved = model.appearance.isDailyQuoteSaved
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (saved) accentColor.copy(alpha = 0.18f) else c.surface2.copy(alpha = 0.72f),
                        border = BorderStroke(
                            1.dp,
                            if (saved) accentColor.copy(alpha = 0.6f) else c.borderSubtle
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 20.dp, bottom = 28.dp)
                            .clickable { onToggleQuoteBookmark(quote.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (saved) FgIcons.BookmarkFilled else FgIcons.Bookmark
                                ),
                                contentDescription = stringResource(
                                    if (saved) R.string.overlay_quote_saved else R.string.overlay_quote_save
                                ),
                                tint = if (saved) accentColor else c.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(
                                    if (saved) R.string.overlay_quote_saved else R.string.overlay_quote_save
                                ),
                                color = if (saved) accentColor else c.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
