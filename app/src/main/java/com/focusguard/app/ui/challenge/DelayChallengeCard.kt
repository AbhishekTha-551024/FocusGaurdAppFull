package com.focusguard.app.ui.challenge

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.DelayStatus

@Composable
internal fun DelayChallengeCard(
    actionDescription: String,
    delayStatus: DelayStatus,
    defaultFormattedHhMm: String,
    initialized: Boolean,
    isBusy: Boolean,
    submissionFailed: Boolean,
    onRequest: () -> Unit,
    onCancelRequest: (Long) -> Unit,
    onClose: () -> Unit
) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    val sizes = FocusTheme.sizes
    val isPending = delayStatus is DelayStatus.Pending
    val countdownText = when (delayStatus) {
        is DelayStatus.Pending -> delayStatus.formattedHhMm
        is DelayStatus.Matured -> "00:00"
        DelayStatus.NoRequest -> defaultFormattedHhMm
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars).union(WindowInsets.displayCutout))
            .imePadding()
            .padding(horizontal = sp.sm, vertical = sp.xxs),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = sizes.rowTwoLine * 5)
                .fillMaxWidth()
                .heightIn(max = maxHeight),
            shape = RoundedCornerShape(FocusTheme.radii.dialog),
            color = c.surface1,
            border = BorderStroke(sizes.borderHairline, c.borderStrong)
        ) {
            Column(
                modifier = Modifier.padding(sp.md),
                verticalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(sp.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.delay_challenge_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = c.textPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(
                            onClick = onClose,
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = sp.sm, vertical = sp.xxs)
                        ) {
                            Text(
                                text = stringResource(R.string.delay_challenge_close_btn),
                                color = c.textSecondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.delay_challenge_explanation),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(FocusTheme.radii.card),
                        color = c.surface2,
                        border = BorderStroke(sizes.borderHairline, c.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.delay_challenge_target_label, actionDescription),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textPrimary,
                            modifier = Modifier.padding(sp.sm)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(FocusTheme.radii.card),
                        color = if (isPending) c.warningSoft else c.accentSoft,
                        border = BorderStroke(sizes.borderHairline, if (isPending) c.warning else c.accentBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(sp.md),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(sp.xxs)
                        ) {
                            Text(
                                text = stringResource(R.string.delay_challenge_remaining_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary
                            )
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.headlineLarge,
                                color = if (isPending) c.warning else c.accent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(
                                    if (isPending) R.string.delay_challenge_pending_note
                                    else R.string.delay_challenge_ready_note
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary
                            )
                        }
                    }
                    if (submissionFailed) {
                        Text(
                            text = stringResource(R.string.delay_challenge_request_failed),
                            color = c.danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(sp.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (delayStatus is DelayStatus.Pending) {
                                onCancelRequest(delayStatus.request.id)
                            } else {
                                onClose()
                            }
                        },
                        enabled = initialized && !isBusy,
                        modifier = Modifier.weight(1f).heightIn(min = sizes.touchTargetMin),
                        shape = RoundedCornerShape(FocusTheme.radii.tile),
                        contentPadding = PaddingValues(horizontal = sp.sm),
                        border = BorderStroke(sizes.borderHairline, if (isPending) c.danger else c.borderStrong)
                    ) {
                        Text(
                            text = stringResource(
                                if (isPending) R.string.delay_challenge_cancel_btn
                                else R.string.delay_challenge_close_btn
                            ),
                            color = if (isPending) c.danger else c.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onRequest,
                        enabled = initialized && !isBusy && !isPending,
                        modifier = Modifier.weight(1f).heightIn(min = sizes.touchTargetMin),
                        shape = RoundedCornerShape(FocusTheme.radii.tile),
                        contentPadding = PaddingValues(horizontal = sp.sm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.accent,
                            contentColor = c.onAccent
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.delay_challenge_request_btn),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
