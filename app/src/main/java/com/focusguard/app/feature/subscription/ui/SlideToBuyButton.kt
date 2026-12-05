package com.focusguard.app.feature.subscription.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.ProPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val CONFIRM_FRACTION = 0.85f
private const val THUMB_WIDTH_FRACTION = 0.34f
private const val DISABLED_ALPHA = 0.45f
private val TrackHeight = 58.dp
private val ThumbInset = 5.dp
private val ThumbMinWidth = 96.dp

/**
 * Coral-red pill with a white thumb. Dragging the thumb past [CONFIRM_FRACTION] of the track fires
 * [onConfirmed] once (with haptic feedback); releasing earlier springs the thumb back.
 * TalkBack users get a single `onClick` action with [accessibilityLabel].
 */
@Composable
fun SlideToBuyButton(
    label: String,
    accessibilityLabel: String,
    enabled: Boolean,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val shape = RoundedCornerShape(50)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(TrackHeight)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .shadow(if (enabled) 14.dp else 0.dp, shape, ambientColor = ProPalette.coralGlow, spotColor = ProPalette.coral)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(ProPalette.coral, ProPalette.coralDeep)))
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = accessibilityLabel
                if (enabled) onClick(label = accessibilityLabel) { onConfirmed(); true } else disabled()
            }
    ) {
        val density = LocalDensity.current
        val insetPx = with(density) { ThumbInset.toPx() }
        val thumbWidth = maxOf(maxWidth * THUMB_WIDTH_FRACTION, ThumbMinWidth)
        val thumbWidthPx = with(density) { thumbWidth.toPx() }
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val maxOffset = (trackWidthPx - thumbWidthPx - insetPx * 2).coerceAtLeast(1f)
        val progress = (offsetX.value / maxOffset).coerceIn(0f, 1f)

        Text(
            text = label,
            color = ProPalette.onCoral,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = thumbWidth)
                .alpha(1f - progress)
        )

        val draggableState = rememberDraggableState { delta ->
            scope.launch { offsetX.snapTo((offsetX.value + delta).coerceIn(0f, maxOffset)) }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset((insetPx + offsetX.value).roundToInt(), 0) }
                .padding(vertical = ThumbInset)
                .width(thumbWidth)
                .fillMaxHeight()
                .clip(shape)
                .background(ProPalette.onCoral)
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    onDragStopped = {
                        if (offsetX.value >= maxOffset * CONFIRM_FRACTION) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            offsetX.animateTo(maxOffset, spring(stiffness = Spring.StiffnessMedium))
                            onConfirmed()
                        }
                        offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = FgIcons.ArrowForward),
                contentDescription = null,
                tint = ProPalette.coral,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
