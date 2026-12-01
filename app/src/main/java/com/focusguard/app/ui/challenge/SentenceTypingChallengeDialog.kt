package com.focusguard.app.ui.challenge

import android.app.Activity
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusguard.app.domain.policy.TypingAttemptLedger
import com.focusguard.app.domain.policy.TypingChallengePolicy
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay

@Composable
fun SentenceTypingChallengeDialog(
    actionDescription: String,
    targetSentence: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val app = LocalContext.current.applicationContext
    val dependencies = remember(app) {
        EntryPointAccessors.fromApplication(app, TypingChallengeDependencies::class.java)
    }
    val policy = remember(dependencies) { dependencies.typingChallengePolicy() }
    val ledger = remember(dependencies) { dependencies.typingAttemptLedger() }
    SentenceTypingChallengeDialog(actionDescription, targetSentence, policy, ledger, onConfirm, onCancel)
}

@Composable
internal fun SentenceTypingChallengeDialog(
    actionDescription: String,
    targetSentence: String,
    policy: TypingChallengePolicy,
    ledger: TypingAttemptLedger,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    var activeSentence by rememberSaveable(targetSentence) {
        mutableStateOf(
            if (targetSentence.trim().length >= 500) {
                CommitmentChallengeGenerator.ensureMinLengthAndSymbols(targetSentence)
            } else {
                CommitmentChallengeGenerator.generate()
            }
        )
    }
    var attemptStart by rememberSaveable(targetSentence) { mutableStateOf<Long?>(null) }
    var penaltyStart by rememberSaveable(targetSentence) { mutableStateOf<Long?>(null) }
    var typedText by rememberSaveable(targetSentence) { mutableStateOf("") }
    var startsToday by remember(ledger) { mutableIntStateOf(policy.attemptsToday(ledger)) }
    var secondsLeft by remember { mutableIntStateOf(policy.secondsRemaining(attemptStart)) }
    var penaltyLeft by remember { mutableIntStateOf(policy.penaltySecondsRemaining(penaltyStart)) }
    val latestCancel by rememberUpdatedState(onCancel)
    val haptic = LocalHapticFeedback.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
    }
    var paused by remember { mutableStateOf(false) }

    LaunchedEffect(attemptStart, penaltyStart) {
        while (true) {
            secondsLeft = policy.secondsRemaining(attemptStart)
            penaltyLeft = policy.penaltySecondsRemaining(penaltyStart)
            if (attemptStart != null && secondsLeft == 0) {
                latestCancel()
                break
            }
            if (attemptStart == null && penaltyLeft == 0) break
            delay(TypingChallengePolicy.MILLIS_PER_SECOND)
        }
    }

    val applySwitchPenalty by rememberUpdatedState {
        typedText = ""
        attemptStart = null
        activeSentence = CommitmentChallengeGenerator.generate(exclude = activeSentence)
        penaltyStart = policy.nowMillis()
        penaltyLeft = TypingChallengePolicy.PENALTY_SECONDS
    }
    DisposableEffect(lifecycle, activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> paused = true
                Lifecycle.Event.ON_STOP -> if (paused && activity?.isChangingConfigurations != true) {
                    applySwitchPenalty()
                    paused = false
                }
                Lifecycle.Event.ON_RESUME -> if (paused) {
                    applySwitchPenalty()
                    paused = false
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val canConfirm = !paused && secondsLeft > 0 &&
        policy.canConfirm(typedText, activeSentence, attemptStart, penaltyStart)
    val matchingPrefix = remember(policy, typedText, activeSentence) { policy.matchingPrefix(typedText, activeSentence) }
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
                )
                window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                @Suppress("DEPRECATION")
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                window.attributes = window.attributes.apply {
                    width = ViewGroup.LayoutParams.MATCH_PARENT
                    height = ViewGroup.LayoutParams.MATCH_PARENT
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        fitInsetsTypes = 0
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            }
        }
        SentenceTypingCard(
            actionDescription = actionDescription,
            sentence = activeSentence,
            typedText = typedText,
            matchingPrefix = matchingPrefix,
            startsToday = startsToday,
            secondsLeft = secondsLeft,
            penaltyLeft = penaltyLeft,
            canConfirm = canConfirm,
            inputEnabled = !paused && penaltyLeft == 0,
            onTextChange = { incoming ->
                if (!paused && policy.penaltySecondsRemaining(penaltyStart) == 0) {
                    val next = policy.edit(typedText, incoming)
                    if (next == null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    } else {
                        if (next.length == typedText.length + 1) {
                            if (attemptStart == null) {
                                attemptStart = policy.startAttemptMillis()
                                startsToday = policy.recordAttempt(ledger)
                            }
                            val last = next.lastIndex
                            if (last < activeSentence.length && next[last] != activeSentence[last]) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        typedText = next
                    }
                }
            },
            onConfirm = {
                if (!paused && policy.canConfirm(typedText, activeSentence, attemptStart, penaltyStart)) onConfirm()
            },
            onCancel = onCancel
        )
    }
}
