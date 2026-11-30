package com.focusguard.app.feature.appblocker.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.feature.appblocker.ui.AppBlockerUiState
import androidx.compose.ui.res.stringResource
import com.focusguard.app.R
import com.focusguard.app.ui.components.AppPickerAction
import com.focusguard.app.ui.components.AppPickerRow
import com.focusguard.app.ui.components.AppPickerScreen

@Composable
fun AppPickerDialog(
    uiState: AppBlockerUiState,
    isAccessibilityEnabled: Boolean,
    isOverlayGranted: Boolean,
    onRefreshPermissions: () -> Unit,
    onRequestPermissions: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleBlock: (AppInfo, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var appToConfirmBlock by remember { mutableStateOf<AppInfo?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AppPickerScreen(
            title = stringResource(R.string.block_picker_title),
            subtitle = stringResource(R.string.block_picker_hint),
            query = uiState.searchQuery,
            entries = uiState.unblockedApps,
            entryKey = { it.packageName },
            onQueryChange = onSearchQueryChange,
            onBack = onDismiss
        ) { app ->
            AppPickerRow(app, onClick = { appToConfirmBlock = app }) {
                AppPickerAction(stringResource(R.string.block_picker_action))
            }
        }

        appToConfirmBlock?.let { target ->
            ConfirmBlockAppDialog(
                targetApp = target,
                isChallengeActive = uiState.isChallengeActive,
                challengeTypeName = uiState.challengeType.name,
                onConfirm = {
                    onRefreshPermissions()
                    if (!isAccessibilityEnabled || !isOverlayGranted) {
                        onRequestPermissions()
                        appToConfirmBlock = null
                    } else {
                        onToggleBlock(target, true)
                        appToConfirmBlock = null
                    }
                },
                onDismiss = { appToConfirmBlock = null }
            )
        }
    }
}

@Composable
private fun ConfirmBlockAppDialog(
    targetApp: AppInfo,
    isChallengeActive: Boolean,
    challengeTypeName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(painter = painterResource(id = FgIcons.Lock), contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                Text("Block ${targetApp.appName}?", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Once added to your blocklist, ${targetApp.appName} will be strictly locked 24/7.",
                    color = c.textPrimary,
                    fontSize = 13.sp
                )
                if (isChallengeActive) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.accentSoft,
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, c.success.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Friction Protection Active: Unblocking this app later will require completing your Accountability Challenge ($challengeTypeName).",
                            color = c.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = c.warningSoft,
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, c.warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No Accountability Challenge set: To prevent impulsive unblocking, we recommend setting up an Accountability Challenge in Settings.",
                            color = c.warning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Text(text = "Do you want to confirm blocking ${targetApp.appName}?", color = c.textSecondary, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!isSubmitting) {
                        isSubmitting = true
                        onConfirm()
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent)
            ) {
                Text("Block App", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
        containerColor = c.surface1,
        shape = RoundedCornerShape(18.dp)
    )
}
