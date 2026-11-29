package com.focusguard.app.feature.settings.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.focusguard.app.R

/**
 * Warning dialog shown when the user tries to *increase* the overlay countdown above the current
 * setting. Increasing the timeout gives the user more time to dismiss the overlay before it closes,
 * which slightly reduces friction resistance — user must explicitly confirm.
 *
 * Kept as a modal (not a full page): it is a single confirm/cancel decision with no state.
 */
@Composable
fun OverlayCountdownIncreaseWarningDialog(
    currentSeconds: Int,
    targetSeconds: Int,
    isChallengeActive: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.overlay_countdown_increase_title)) },
        text = {
            val currentLabel = pluralStringResource(
                id = R.plurals.overlay_countdown_seconds,
                count = currentSeconds,
                currentSeconds
            )
            val targetLabel = pluralStringResource(
                id = R.plurals.overlay_countdown_seconds,
                count = targetSeconds,
                targetSeconds
            )
            val bodyRes = if (isChallengeActive)
                R.string.overlay_countdown_increase_body_challenge
            else
                R.string.overlay_countdown_increase_body
            Text(
                text = stringResource(bodyRes, currentLabel, targetLabel)
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.overlay_countdown_increase_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
