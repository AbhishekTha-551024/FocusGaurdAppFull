package com.focusguard.app.core.designsystem.components.dial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.designsystem.theme.FocusTimeDisplayStyle
import com.focusguard.app.domain.dial.DialDetentPolicy

/**
 * Fine-tune hours & minutes modal opened when tapping the center disc of [FocusDial].
 */
@Composable
fun FocusDialFineTuneDialog(
    initialMinutes: Int,
    minMinutes: Int = DialDetentPolicy.MIN_MINUTES,
    maxMinutes: Int = DialDetentPolicy.MAX_MINUTES,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    val feedback = LocalFocusFeedback.current
    val view = LocalView.current

    var draftMinutes by remember { mutableIntStateOf(initialMinutes.coerceIn(minMinutes, maxMinutes)) }
    val maxHours = maxMinutes / 60
    val hours = draftMinutes / 60
    val mins = draftMinutes % 60

    fun applyChange(newTotal: Int, isMajor: Boolean = false) {
        val clamped = newTotal.coerceIn(minMinutes, maxMinutes)
        if (clamped == draftMinutes) {
            feedback?.onBoundaryBump(view)
        } else {
            draftMinutes = clamped
            feedback?.onDialDetent(isMajor, view)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(FocusTheme.radii.dialog),
            color = c.surface1,
            border = BorderStroke(1.dp, c.borderStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.focus_dial_fine_tune_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )

                Text(
                    text = FocusDialGeometry.formatDialClock(draftMinutes),
                    style = FocusTimeDisplayStyle.copy(fontSize = 36.sp),
                    color = c.accent
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FineTuneUnitColumn(
                        label = stringResource(R.string.focus_dial_hours_label),
                        value = hours,
                        onDecrement = { applyChange(draftMinutes - 60, isMajor = true) },
                        onIncrement = { if (hours < maxHours) applyChange(draftMinutes + 60, isMajor = true) },
                        modifier = Modifier.weight(1f)
                    )
                    FineTuneUnitColumn(
                        label = stringResource(R.string.focus_dial_minutes_label),
                        value = mins,
                        onDecrement = { applyChange(draftMinutes - 1, isMajor = DialDetentPolicy.isMajorDetent(draftMinutes - 1)) },
                        onIncrement = { applyChange(draftMinutes + 1, isMajor = DialDetentPolicy.isMajorDetent(draftMinutes + 1)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(FocusTheme.radii.tile),
                        border = BorderStroke(1.dp, c.borderSubtle),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(stringResource(R.string.focus_dial_cancel), color = c.textSecondary)
                    }
                    Button(
                        onClick = {
                            feedback?.onPresetSnap(view)
                            onConfirm(draftMinutes)
                        },
                        shape = RoundedCornerShape(FocusTheme.radii.tile),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(stringResource(R.string.focus_dial_apply), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FineTuneUnitColumn(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Surface(
        shape = RoundedCornerShape(FocusTheme.radii.tile),
        color = c.surface2,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(label, color = c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onDecrement,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = c.surface3, contentColor = c.textPrimary),
                    modifier = Modifier.size(FocusTheme.sizes.touchTargetMin)
                ) {
                    Text("-", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = String.format("%02d", value),
                    style = FocusTimeDisplayStyle.copy(fontSize = 20.sp),
                    color = c.textPrimary
                )
                FilledTonalIconButton(
                    onClick = onIncrement,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = c.surface3, contentColor = c.textPrimary),
                    modifier = Modifier.size(FocusTheme.sizes.touchTargetMin)
                ) {
                    Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
