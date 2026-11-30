package com.focusguard.app.ui.challenge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    val attempts = stringResource(R.string.typing_challenge_attempts)
    val used = stringResource(R.string.typing_challenge_used, startsToday)
    val attemptTime = stringResource(R.string.typing_challenge_timer, time)
    val penalty = if (penaltyLeft > 0) stringResource(R.string.typing_challenge_penalty, penaltyLeft) else null
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FocusTheme.spacing.xxs)) {
        if (compact) {
            Text(
                text = penalty ?: stringResource(R.string.typing_challenge_compact, time),
                color = if (penalty == null) c.textPrimary else c.danger,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { contentDescription = penalty ?: "$attempts. $used. $attemptTime" }
            )
        } else {
            Text(stringResource(R.string.typing_challenge_title), color = c.textPrimary, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.typing_challenge_action, actionDescription.trimEnd('.')),
                color = c.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(attempts, color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
            Text(used, color = c.textSecondary, style = MaterialTheme.typography.labelSmall)
            Text(
                penalty ?: attemptTime,
                color = if (penalty != null) c.danger else c.textPrimary,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
