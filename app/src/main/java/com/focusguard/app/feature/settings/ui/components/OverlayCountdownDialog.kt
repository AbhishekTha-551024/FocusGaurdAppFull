package com.focusguard.app.feature.settings.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.focusguard.app.R

private val COUNTDOWN_OPTIONS = listOf(5, 10, 15, 20, 30, 60)

/**
 * Modal dialog for selecting the overlay auto-dismiss countdown (kept as modal per design — small,
 * single-purpose choice; shared-axis full-page would be disproportionate).
 */
@Composable
fun OverlayCountdownDialog(
    currentSeconds: Int,
    onSelectCountdown: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by rememberSaveable(currentSeconds) { mutableIntStateOf(currentSeconds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.overlay_countdown_dialog_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.overlay_countdown_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                COUNTDOWN_OPTIONS.forEach { sec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = sec }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == sec,
                            onClick = { selected = sec }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = pluralStringResource(
                                id = R.plurals.overlay_countdown_seconds,
                                count = sec,
                                sec
                            ),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelectCountdown(selected) }) {
                Text(stringResource(R.string.common_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
