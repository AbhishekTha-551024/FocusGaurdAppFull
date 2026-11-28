package com.focusguard.app.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.annotation.DrawableRes
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Tactile "Hold to lock in" confirmation CTA that prevents accidental Deep Focus activation
 * while exposing direct accessibility activation for TalkBack / switch-access users.
 */
@Composable
fun HoldToLockButton(
    text: String,
    holdHintText: String,
    @DrawableRes icon: Int,
    enabled: Boolean,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    holdDurationMs: Int = 650
) {
    val c = FocusTheme.colors
    val feedback = LocalFocusFeedback.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    val latestConfirmed by rememberUpdatedState(onConfirmed)

    val progress = remember { Animatable(0f) }
    var isPressed by remember { mutableStateOf(false) }
    var showTapHint by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.985f else 1f,
        animationSpec = FocusMotion.tactileSpring(),
        label = "holdBtnScale"
    )

    Surface(
        shape = RoundedCornerShape(FocusTheme.radii.tile),
        color = if (enabled) c.surface2 else c.surface1,
        border = BorderStroke(1.2.dp, if (enabled) c.accentBorder else c.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                role = Role.Button
                onClick(label = text) {
                    if (enabled) {
                        feedback?.onLockConfirm(view)
                        latestConfirmed()
                        true
                    } else {
                        false
                    }
                }
            }
            .pointerInput(enabled, holdDurationMs) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        showTapHint = false
                        var confirmed = false
                        coroutineScope {
                            val animJob = launch {
                                progress.snapTo(0f)
                                progress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = if (reducedMotion) 250 else holdDurationMs,
                                        easing = LinearEasing
                                    )
                                )
                                confirmed = true
                                feedback?.onLockConfirm(view)
                                latestConfirmed()
                            }
                            val releasedCleanly = tryAwaitRelease()
                            isPressed = false
                            if (!confirmed) {
                                animJob.cancel()
                                launch {
                                    progress.animateTo(0f, tween(FocusMotion.FAST_MS))
                                }
                                if (releasedCleanly) {
                                    showTapHint = true
                                    feedback?.onBoundaryBump(view)
                                }
                            }
                        }
                    }
                )
            }
    ) {
        val fillFraction = progress.value
        val fillColor = c.accent
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    if (fillFraction > 0f) {
                        drawRect(
                            color = fillColor,
                            size = Size(size.width * fillFraction, size.height)
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val contentColor = if (fillFraction > 0.45f) c.onAccent else if (enabled) c.textPrimary else c.textDisabled
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = if (fillFraction > 0.45f) c.onAccent else c.accent,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = if (showTapHint) holdHintText else text,
                    color = contentColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}
