package com.focusguard.app.ui.challenge

import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.DelayStatus
import com.focusguard.app.domain.policy.DelayChallengePolicy
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DelayChallengeDialog(
    challenge: ActiveChallengeState,
    onDismiss: () -> Unit
) {
    val appContext = LocalContext.current.applicationContext
    val deps = remember(appContext) {
        EntryPointAccessors.fromApplication(appContext, DelayChallengeDependencies::class.java)
    }
    val repository = remember(deps) { deps.delayChallengeGateway() }
    val scope = rememberCoroutineScope()

    var delayStatus by remember(challenge.changeType, challenge.targetId) {
        mutableStateOf<DelayStatus>(DelayStatus.NoRequest)
    }
    var requiredDelayMs by remember { mutableLongStateOf(DelayChallengePolicy.DEFAULT_DELAY_MS) }
    var isBusy by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
    var submissionFailed by remember(challenge.changeType, challenge.targetId) { mutableStateOf(false) }
    var sawPending by remember(challenge.changeType, challenge.targetId) { mutableStateOf(false) }

    suspend fun refreshStatus() {
        if (isBusy) return
        requiredDelayMs = repository.requiredDelayDurationMs()
        val evaluated = repository.evaluateDelayStatus(challenge.changeType, challenge.targetId)
        if (isBusy) return
        when (evaluated) {
            is DelayStatus.Pending -> {
                sawPending = true
                delayStatus = evaluated
            }
            is DelayStatus.Matured -> {
                repository.reconcilePendingChanges()
                onDismiss()
            }
            DelayStatus.NoRequest -> {
                if (sawPending) {
                    onDismiss()
                } else {
                    delayStatus = DelayStatus.NoRequest
                }
            }
        }
        initialized = true
    }

    LaunchedEffect(challenge.changeType, challenge.targetId) {
        while (true) {
            refreshStatus()
            delay(1_000L)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, challenge.changeType, challenge.targetId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch { refreshStatus() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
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

        DelayChallengeCard(
            actionDescription = challenge.description,
            delayStatus = delayStatus,
            defaultFormattedHhMm = DelayChallengePolicy.formatRemainingHhMm(requiredDelayMs),
            initialized = initialized,
            isBusy = isBusy,
            submissionFailed = submissionFailed,
            onRequest = {
                if (!isBusy) {
                    isBusy = true
                    submissionFailed = false
                    scope.launch {
                        try {
                            val result = repository.requestDelayChange(
                                changeType = challenge.changeType,
                                targetId = challenge.targetId,
                                targetName = challenge.targetName,
                                targetPayload = challenge.targetPayload
                            )
                            when (result) {
                                is DelayStatus.Matured -> {
                                    repository.reconcilePendingChanges()
                                    onDismiss()
                                }
                                is DelayStatus.Pending -> {
                                    sawPending = true
                                    delayStatus = result
                                    if (challenge.changeType == ChangeType.DISABLE_DISTRACTION_FEED) onDismiss()
                                }
                                DelayStatus.NoRequest -> submissionFailed = true
                            }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            submissionFailed = true
                        } finally {
                            isBusy = false
                        }
                    }
                }
            },
            onCancelRequest = { pendingId ->
                if (!isBusy) {
                    isBusy = true
                    scope.launch {
                        try {
                            sawPending = false
                            repository.cancelPendingChange(pendingId)
                            onDismiss()
                        } finally {
                            isBusy = false
                        }
                    }
                }
            },
            onClose = onDismiss
        )
    }
}
