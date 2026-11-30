package com.focusguard.app.ui.challenge

import android.os.SystemClock
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.focusguard.app.domain.policy.TypingAttemptLedger
import com.focusguard.app.domain.policy.TypingChallengeClock
import com.focusguard.app.domain.policy.TypingChallengePolicy

@Composable
internal fun TypingChallengePreview() {
    var open by rememberSaveable { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf("") }
    var attempts by rememberSaveable { mutableIntStateOf(0) }
    val policy = remember {
        TypingChallengePolicy(object : TypingChallengeClock {
            override fun elapsedMillis(): Long = SystemClock.elapsedRealtime()
            override fun dayKey() = "preview"
        })
    }
    val ledger = remember {
        object : TypingAttemptLedger {
            override fun count(dayKey: String) = attempts
            override fun recordStart(dayKey: String): Int = (++attempts)
        }
    }

    Row {
        Button(onClick = { open = true }) { Text("Typing challenge preview") }
        Text(result)
    }
    if (open) {
        SentenceTypingChallengeDialog(
            actionDescription = "verify the preview",
            targetSentence = CommitmentChallengeGenerator.SENTENCE_POOL.first(),
            policy = policy,
            ledger = ledger,
            onConfirm = { result = "Verified"; open = false },
            onCancel = { result = "Closed"; open = false }
        )
    }
}
