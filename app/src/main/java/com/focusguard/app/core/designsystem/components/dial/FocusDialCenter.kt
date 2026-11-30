package com.focusguard.app.core.designsystem.components.dial

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.designsystem.theme.FocusTimeDisplayStyle
import com.focusguard.app.domain.dial.DialDetentPolicy

private const val HOURS_PANEL_WIDTH_FRACTION = 0.87f
private const val HOURS_PANEL_HEIGHT_FRACTION = 0.69f
private const val CENTER_PRESSED_SCALE = 0.985f

@Composable
internal fun FocusDialCenter(
    minutes: Int,
    maxHours: Int,
    dialSize: Dp,
    hoursOpen: Boolean,
    dragging: Boolean,
    reducedMotion: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onOpenStepper: () -> Unit,
    onHoursChanged: (Int) -> Unit
) {
    val colors = FocusTheme.colors
    val sizes = FocusTheme.sizes
    val dial = FocusTheme.dial
    val scale by animateFloatAsState(
        targetValue = if (dragging && !reducedMotion) CENTER_PRESSED_SCALE else 1f,
        animationSpec = FocusMotion.tactileSpring(),
        label = "dial center press"
    )
    val discSize = (dialSize * FocusDialGeometry.CENTER_DISC_VISUAL_FRACTION).coerceAtLeast(sizes.rowSingle)
    val panelWidth = dialSize * HOURS_PANEL_WIDTH_FRACTION
    val panelHeight = (dialSize * HOURS_PANEL_HEIGHT_FRACTION)
        .coerceIn(minOf(sizes.rowTwoLine + sizes.touchTargetMin * 2, dialSize), dialSize)
    val motion = tween<Float>(FocusMotion.FAST_MS, easing = FocusMotion.EaseOutQuint)
    val panelScale = discSize.value / panelWidth.value
    val label = stringResource(R.string.focus_dial_set_hours)
    val duration = FocusDialGeometry.formatDurationSummary(minutes)
    val tap = if (hoursOpen) Modifier else Modifier
        .clip(CircleShape)
        .clickable(role = Role.Button, onClickLabel = label, onClick = onOpen)
        .semantics {
            contentDescription = label
            stateDescription = duration
        }

    Box(contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = !hoursOpen,
            enter = if (reducedMotion) EnterTransition.None else fadeIn(motion),
            exit = if (reducedMotion) ExitTransition.None else fadeOut(motion)
        ) {
            Surface(
                modifier = Modifier.size(discSize)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .then(tap),
                shape = CircleShape,
                color = dial.centerDisc,
                border = BorderStroke(sizes.borderMedium, dial.centerBorder)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = FocusTheme.spacing.sm)
                        .clearAndSetSemantics { },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        FocusDialGeometry.formatDialClock(minutes),
                        style = FocusTimeDisplayStyle.copy(fontSize = MaterialTheme.typography.headlineLarge.fontSize),
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    Text(label, color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        AnimatedVisibility(
            visible = hoursOpen,
            enter = if (reducedMotion) EnterTransition.None else fadeIn(motion) + scaleIn(motion, panelScale),
            exit = if (reducedMotion) ExitTransition.None else fadeOut(motion) + scaleOut(motion, panelScale)
        ) {
            Surface(
                modifier = Modifier.size(panelWidth, panelHeight),
                shape = RoundedCornerShape(FocusTheme.radii.dialog),
                color = dial.centerDisc,
                border = BorderStroke(sizes.borderMedium, dial.centerBorder)
            ) {
                FocusDialHours(
                    hours = minutes / DialDetentPolicy.MINUTES_PER_REVOLUTION,
                    maxHours = maxHours,
                    enabled = hoursOpen,
                    reducedMotion = reducedMotion,
                    onHoursChanged = onHoursChanged,
                    onOpenStepper = onOpenStepper,
                    onDone = onClose
                )
            }
        }
    }
}
