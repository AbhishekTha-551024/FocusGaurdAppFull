package com.focusguard.app.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusMonoFontFamily
import com.focusguard.app.core.designsystem.theme.FocusSansFontFamily
import com.focusguard.app.core.designsystem.theme.FocusTheme

enum class FocusSplashVariant {
    PRECISION_RING,
    OBSIDIAN_HALO,
    CRISP_PULSE
}

/**
 * Branded FocusGuard splash reveal rendered inside the obsidian design system.
 * Completes inside 450ms (instant under reduced-motion) so cold start never stalls.
 */
@Composable
fun FocusSplashScreen(
    modifier: Modifier = Modifier,
    variant: FocusSplashVariant = FocusSplashVariant.PRECISION_RING,
    replayTrigger: Int = 0,
    onAnimationSettled: (() -> Unit)? = null
) {
    val c = FocusTheme.colors
    val reducedMotion = rememberReducedMotion()
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(variant, replayTrigger, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
            onAnimationSettled?.invoke()
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 440, easing = FocusMotion.EaseOutQuint)
            )
            onAnimationSettled?.invoke()
        }
    }

    val p = progress.value

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.background),
        contentAlignment = Alignment.Center
    ) {
        FocusSplashVisualContent(
            variant = variant,
            progress = p,
            badgeSize = 112.dp
        )
    }
}

@Composable
fun FocusSplashVisualContent(
    variant: FocusSplashVariant,
    progress: Float,
    badgeSize: Dp = 96.dp,
    showWordmark: Boolean = true,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    val emblemScale = when (variant) {
        FocusSplashVariant.CRISP_PULSE -> 0.88f + 0.12f * progress
        else -> 0.94f + 0.06f * progress
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(badgeSize)
                .graphicsLayer {
                    scaleX = emblemScale
                    scaleY = emblemScale
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerR = size.minDimension / 2f - 4.dp.toPx()
                when (variant) {
                    FocusSplashVariant.PRECISION_RING -> {
                        drawCircle(
                            color = c.surface2,
                            radius = outerR,
                            center = center,
                            style = Stroke(width = 3.5.dp.toPx())
                        )
                        drawArc(
                            color = c.accent,
                            startAngle = -90f,
                            sweepAngle = 295f * progress,
                            useCenter = false,
                            topLeft = Offset(center.x - outerR, center.y - outerR),
                            size = Size(outerR * 2f, outerR * 2f),
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    FocusSplashVariant.OBSIDIAN_HALO -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(c.accent.copy(alpha = 0.24f * progress), Color.Transparent),
                                center = center,
                                radius = outerR
                            ),
                            radius = outerR * (0.65f + 0.35f * progress),
                            center = center
                        )
                    }
                    FocusSplashVariant.CRISP_PULSE -> {
                        drawCircle(
                            color = c.accentBorder,
                            radius = outerR * 0.86f,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
            }
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(badgeSize * 0.84f)
            )
        }

        if (showWordmark) {
            Spacer(Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.app_name),
                fontFamily = FocusSansFontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary,
                modifier = Modifier.graphicsLayer { alpha = (progress * 1.35f).coerceIn(0f, 1f) }
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.splash_tagline),
                fontFamily = FocusMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp,
                color = c.accent,
                modifier = Modifier.graphicsLayer { alpha = ((progress - 0.15f) * 1.4f).coerceIn(0f, 1f) }
            )
        }
    }
}
