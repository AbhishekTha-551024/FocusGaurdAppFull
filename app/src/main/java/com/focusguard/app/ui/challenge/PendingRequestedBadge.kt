package com.focusguard.app.ui.challenge

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme

@Composable
fun PendingRequestedBadge(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    remainingText: String? = null
) {
    val c = FocusTheme.colors
    val baseLabel = stringResource(R.string.delay_challenge_requested_badge)
    val label = if (remainingText.isNullOrBlank()) baseLabel else "$baseLabel · $remainingText"
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(FocusTheme.radii.pill),
        color = c.dangerSoft,
        contentColor = c.danger,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(
                horizontal = FocusTheme.spacing.sm,
                vertical = FocusTheme.spacing.xxs
            )
        )
    }
}
