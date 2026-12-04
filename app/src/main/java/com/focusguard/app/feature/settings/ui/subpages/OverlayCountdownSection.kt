package com.focusguard.app.feature.settings.ui.subpages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.settings.ui.components.OverlayCountdownDialog
import com.focusguard.app.feature.settings.ui.components.OverlayCountdownIncreaseWarningDialog
import com.focusguard.app.ui.challenge.PendingRequestedBadge

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverlayCountdownSection(
    blockCountdownSeconds: Int,
    isLowerCountdownPending: Boolean,
    isChallengeActive: Boolean,
    onSetCountdown: (Int) -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    var showCountdownDialog by rememberSaveable { mutableStateOf(false) }
    var pendingCountdownIncrease by rememberSaveable { mutableStateOf<Int?>(null) }

    Surface(
        shape = RoundedCornerShape(r.card),
        color = c.surface1,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (isLowerCountdownPending) {
                    onSetCountdown((blockCountdownSeconds - 1).coerceAtLeast(1))
                } else {
                    showCountdownDialog = true
                }
            }
    ) {
        Row(
            modifier = Modifier.padding(sp.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(sp.sm),
                    verticalArrangement = Arrangement.spacedBy(sp.xxs)
                ) {
                    Text(
                        text = stringResource(R.string.overlay_countdown_title),
                        color = c.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (isLowerCountdownPending) {
                        PendingRequestedBadge(
                            onClick = { onSetCountdown((blockCountdownSeconds - 1).coerceAtLeast(1)) },
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.overlay_countdown_value, blockCountdownSeconds),
                    color = c.textSecondary,
                    fontSize = 12.5.sp
                )
            }
            Icon(
                painter = painterResource(id = FgIcons.ChevronRight),
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showCountdownDialog) {
        OverlayCountdownDialog(
            currentSeconds = blockCountdownSeconds,
            onSelectCountdown = { sec ->
                if (sec > blockCountdownSeconds) {
                    pendingCountdownIncrease = sec
                } else {
                    onSetCountdown(sec)
                    showCountdownDialog = false
                }
            },
            onDismiss = { showCountdownDialog = false }
        )
    }

    pendingCountdownIncrease?.let { targetSec ->
        OverlayCountdownIncreaseWarningDialog(
            currentSeconds = blockCountdownSeconds,
            targetSeconds = targetSec,
            isChallengeActive = isChallengeActive,
            onConfirm = {
                onSetCountdown(targetSec)
                pendingCountdownIncrease = null
                showCountdownDialog = false
            },
            onDismiss = { pendingCountdownIncrease = null }
        )
    }
}
