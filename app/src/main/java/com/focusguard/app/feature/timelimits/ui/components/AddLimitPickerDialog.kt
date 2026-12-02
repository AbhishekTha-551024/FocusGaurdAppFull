package com.focusguard.app.feature.timelimits.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.feature.timelimits.ui.TimeLimitUiState
import com.focusguard.app.ui.challenge.PendingRequestedBadge
import com.focusguard.app.ui.components.AppPickerAction
import com.focusguard.app.ui.components.AppPickerRow
import com.focusguard.app.ui.components.AppPickerScreen

@Composable
fun AddLimitPickerDialog(
    uiState: TimeLimitUiState,
    onSearchQueryChange: (String) -> Unit,
    onSetLimit: (AppInfo, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedApp by remember { mutableStateOf<AppInfo?>(null) }
    var chosenMinutes by remember { mutableIntStateOf(30) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AppPickerScreen(
            title = stringResource(R.string.limit_picker_title),
            subtitle = stringResource(R.string.limit_picker_hint),
            query = uiState.searchQuery,
            entries = uiState.filteredApps,
            entryKey = { it.appInfo.packageName },
            onQueryChange = onSearchQueryChange,
            onBack = onDismiss
        ) { model ->
            val detail = if (model.isLimitConfigured) {
                stringResource(R.string.limit_picker_details, model.dailyLimitMinutes, model.usedMinutesToday)
            } else {
                stringResource(R.string.limit_picker_no_cap)
            }
            AppPickerRow(model.appInfo, onClick = {
                if (model.appInfo.packageName in uiState.pendingLimitChangeTypes) {
                    onSetLimit(model.appInfo, model.dailyLimitMinutes)
                    onDismiss()
                } else {
                    selectedApp = model.appInfo
                }
            }, subtitle = detail) {
                if (model.appInfo.packageName in uiState.pendingLimitChangeTypes) {
                    PendingRequestedBadge(onClick = {
                        onSetLimit(model.appInfo, model.dailyLimitMinutes)
                        onDismiss()
                    })
                } else if (model.isLimitConfigured) {
                    Text(
                        stringResource(R.string.limit_picker_active),
                        color = FocusTheme.colors.textSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                } else {
                    AppPickerAction(stringResource(R.string.limit_picker_action))
                }
            }
        }

        selectedApp?.let { app ->
            LimitMinutesPickerSubDialog(
                app = app,
                chosenMinutes = chosenMinutes,
                onMinutesChange = { chosenMinutes = it },
                onConfirm = { minutes ->
                    onSetLimit(app, minutes)
                    selectedApp = null
                },
                onDismiss = { selectedApp = null }
            )
        }
    }
}
