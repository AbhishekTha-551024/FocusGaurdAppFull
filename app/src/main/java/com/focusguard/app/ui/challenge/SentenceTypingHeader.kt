package com.focusguard.app.ui.challenge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import java.util.Locale

@Composable
internal fun SentenceTypingHeader(
    actionDescription: String,
    startsToday: Int,
    secondsLeft: Int,
    penaltyLeft: Int,
    compact: Boolean
) {
    val c = FocusTheme.colors
    val time = String.format(Locale.getDefault(), "%02d:%02d", secondsLeft / 60, secondsLeft % 60)
    val statsSummary = stringResource(R.string.typing_challenge_stats_row, startsToday, time)
    val penalty = if (penaltyLeft > 0) stringResource(R.string.typing_challenge_penalty, penaltyLeft) else null
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FocusTheme.spacing.xxs)) {
        if (compact) {
            Row(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = penalty ?: statsSummary
                },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.typing_challenge_title),
                    modifier = Modifier.weight(1f),
                    color = c.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = penalty ?: time,
                    color = if (penalty == null) c.textPrimary else c.danger,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else {
            Text(
                text = stringResource(R.string.typing_challenge_title),
                color = c.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.typing_challenge_action, actionDescription.trimEnd('.')),
                color = c.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (penalty != null) {
                Text(
                    text = penalty,
                    color = c.danger,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                        contentDescription = statsSummary
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.typing_challenge_stats_prefix, startsToday),
                        modifier = Modifier.weight(1f, fill = false),
                        color = c.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = time,
                        color = c.textPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
