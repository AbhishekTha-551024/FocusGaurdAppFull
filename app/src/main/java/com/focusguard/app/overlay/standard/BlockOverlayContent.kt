package com.focusguard.app.overlay.standard

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusObsidianColors
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.designsystem.theme.LocalFocusColors
import com.focusguard.app.domain.model.BlockPrimaryAction
import com.focusguard.app.domain.model.BlockSecondaryAction
import com.focusguard.app.overlay.manager.ActiveBlockOverlayState

private val COMPACT_SHIELD_HEIGHT: Dp = 520.dp

@Composable
fun BlockOverlayContent(
    activeState: ActiveBlockOverlayState,
    wallpaperBitmap: Bitmap? = null,
    presetId: Int = 0,
    dimAlpha: Float = 0.55f,
    onDismiss: () -> Unit = {},
    onGoBack: () -> Unit = onDismiss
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

    val useDarkPhotoSurface = (wallpaperBitmap != null && !wallpaperBitmap.isRecycled) || presetId != 0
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
            if (wallpaperBitmap != null && !wallpaperBitmap.isRecycled) {
                Image(
                    bitmap = wallpaperBitmap.asImageBitmap(),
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight)
                        .padding(
                            horizontal = if (compact) 20.dp else 28.dp,
                            vertical = if (compact) 16.dp else 40.dp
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

                    if (isTimeUp.value && model.secondaryAction == BlockSecondaryAction.GO_BACK) {
                        Spacer(Modifier.height(10.dp))
                        BlockSecondaryActionButton(
                            label = stringResource(R.string.block_action_go_back),
                            onClick = onGoBack
                        )
                    }

                    if (!compact && !customMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 20.dp)
                        ) {
                            BreathingDots(accentColor = accentColor)
                            Text(
                                text = customMessage,
                                color = c.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
