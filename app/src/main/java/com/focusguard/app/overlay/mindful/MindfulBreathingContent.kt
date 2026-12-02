package com.focusguard.app.overlay.mindful

import android.os.SystemClock
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.components.DurationPicker
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.policy.MindfulTimingPolicy
import kotlinx.coroutines.delay

private val sessionPresets = listOf(1, 5, 10, 15, 30, 60)

@Composable
fun MindfulBreathingContent(
    appName: String,
    breathingDurationSeconds: Int,
    deadlineElapsedMs: Long,
    onContinue: (Int) -> Unit,
    onWalkAway: () -> Unit
) {
    val colors = FocusTheme.colors
    val spacing = FocusTheme.spacing
    val sizes = FocusTheme.sizes
    val reducedMotion = rememberReducedMotion()
    var remaining by remember { mutableIntStateOf(breathingDurationSeconds) }
    var selectedMinutes by remember { mutableStateOf<Int?>(null) }
    val ready = remaining == 0
    LaunchedEffect(deadlineElapsedMs) {
        while (remaining > 0) {
            val now = SystemClock.elapsedRealtime()
            remaining = MindfulTimingPolicy.remainingBreathSeconds(deadlineElapsedMs, now)
            if (remaining > 0) delay(MindfulTimingPolicy.millisUntilBreathTick(deadlineElapsedMs, now))
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()
            .padding(horizontal = spacing.xxl, vertical = spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(vertical = spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.lg)
            ) {
                Text(
                    stringResource(R.string.mindful_pause_app, appName),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accent,
                    textAlign = TextAlign.Center
                )
                if (ready) {
                    Text(
                        stringResource(R.string.mindful_session_duration),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    DurationPicker(
                        selectedValue = selectedMinutes,
                        range = MindfulTimingPolicy.allowanceMinutesRange,
                        presets = sessionPresets,
                        rangeHint = stringResource(R.string.mindful_allowance_range),
                        formatValue = { stringResource(R.string.duration_value_minutes, it) },
                        onValueChange = { selectedMinutes = it }
                    )
                } else {
                    Box(Modifier.size(sizes.breathRing), contentAlignment = Alignment.Center) {
                        BreathingRing(animated = !reducedMotion)
                        Text(
                            stringResource(R.string.mindful_breath_clock, remaining / 60, remaining % 60),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        stringResource(R.string.mindful_pause_breathe),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        val action = Modifier.fillMaxWidth().heightIn(min = sizes.touchTargetMin)
        if (ready) {
            val minutes = selectedMinutes
            Button(
                onClick = { minutes?.let(onContinue) },
                enabled = minutes != null,
                modifier = action,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Text(
                    if (minutes == null) stringResource(R.string.mindful_session_continue)
                    else stringResource(R.string.mindful_pause_continue, minutes),
                    textAlign = TextAlign.Center
                )
            }
        }
        TextButton(onClick = onWalkAway, modifier = action) {
            Text(stringResource(R.string.mindful_pause_walk_away))
        }
    }
}

@Composable
private fun BreathingRing(animated: Boolean) {
    val colors = FocusTheme.colors
    val sizes = FocusTheme.sizes
    val layer = if (animated) {
        val transition = rememberInfiniteTransition(label = "mindfulBreath")
        val scale by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.84f,
            animationSpec = infiniteRepeatable(tween(FocusMotion.BREATH_HALF_CYCLE_MS), RepeatMode.Reverse),
            label = "ringScale"
        )
        Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    } else {
        Modifier
    }
    Box(
        Modifier.size(sizes.breathRing).then(layer)
            .background(colors.accentSoft, CircleShape)
            .border(sizes.borderMedium, colors.accentBorder, CircleShape)
    )
}
