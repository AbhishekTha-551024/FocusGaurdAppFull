package com.focusguard.app.feature.schedules.ui
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.database.entity.ScheduleEntity
import com.focusguard.app.feature.schedules.ui.components.*
import com.focusguard.app.ui.components.rememberOverlayAndAccessibilityPermissionState
import com.focusguard.app.ui.theme.FocusGuardTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    uiState: ScheduleUiState,
    onOpenAddDialog: () -> Unit,
    onCloseAddDialog: () -> Unit,
    onAddSchedule: (String, String?, String?, Int, Int, Int) -> Unit,
    onDeleteSchedule: (Long, String) -> Unit,
    onToggleSchedule: (ScheduleEntity, Boolean) -> Unit,
    onChallengeSuccess: (Context) -> Unit = {},
    onCancelChallenge: () -> Unit = {},
    onActivateChallenge: (ChallengeType, String) -> Unit = { _, _ -> },
    onDismissAccountability: () -> Unit = {}
) {
    val context = LocalContext.current
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { snackbarHostState.showSnackbar(it) }
    }

    val permissionState = rememberOverlayAndAccessibilityPermissionState(context)
    val isAccessibilityEnabled = permissionState.isAccessibilityEnabled
    val isOverlayGranted = permissionState.isOverlayGranted

    FocusGuardTheme {
        val c = FocusTheme.colors
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = { ScheduleTopBar(count = uiState.schedules.size) },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        permissionState.refresh()
                        if (!isAccessibilityEnabled || !isOverlayGranted) {
                            showPermissionsDialog = true
                        } else {
                            onOpenAddDialog()
                        }
                    },
                    containerColor = c.warning,
                    contentColor = c.onWarning,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(painter = painterResource(id = FgIcons.Add), contentDescription = "Add Schedule", modifier = Modifier.size(28.dp))
                }
            },
            containerColor = c.background
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(Brush.verticalGradient(listOf(c.background, c.surface1, c.background)))
            ) {
                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = c.warning)
                            Text("Loading schedules...", color = c.textSecondary, fontSize = 13.sp)
                        }
                    }
                } else if (uiState.schedules.isEmpty()) {
                    ScheduleEmptyState(onOpenAddDialog = {
                        permissionState.refresh()
                        if (!isAccessibilityEnabled || !isOverlayGranted) showPermissionsDialog = true else onOpenAddDialog()
                    })
                } else {
                    ScheduleList(
                        schedules = uiState.schedules,
                        pendingScheduleIds = uiState.pendingScheduleChangeTypes.keys,
                        onToggleSchedule = onToggleSchedule,
                        onDeleteSchedule = onDeleteSchedule
                    )
                }

                ScheduleDialogsHost(
                    uiState = uiState,
                    context = context,
                    showPermissionsDialog = showPermissionsDialog,
                    showDisclosureDialog = showDisclosureDialog,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    isOverlayGranted = isOverlayGranted,
                    onCloseAddDialog = onCloseAddDialog,
                    onAddSchedule = onAddSchedule,
                    onClosePermissions = { showPermissionsDialog = false },
                    onOpenDisclosure = {
                        showPermissionsDialog = false
                        showDisclosureDialog = true
                    },
                    onCloseDisclosure = { showDisclosureDialog = false },
                    onActivateChallenge = onActivateChallenge,
                    onDismissAccountability = onDismissAccountability,
                    onChallengeSuccess = onChallengeSuccess,
                    onCancelChallenge = onCancelChallenge
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleTopBar(count: Int) {
    val c = FocusTheme.colors
    TopAppBar(
        title = {
            Column {
                Text(text = "Focus Schedules", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    text = if (count == 0) "No schedules active" else "$count schedule${if (count > 1) "s" else ""} configured",
                    color = if (count > 0) c.warning else c.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background)
    )
}

@Composable
private fun ScheduleList(
    schedules: List<ScheduleEntity>,
    pendingScheduleIds: Set<String>,
    onToggleSchedule: (ScheduleEntity, Boolean) -> Unit,
    onDeleteSchedule: (Long, String) -> Unit
) {
    val c = FocusTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "ACTIVE SCHEDULES (${schedules.size})",
                color = c.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
        }
        items(schedules, key = { "sched_${it.id}_${it.title}" }) { schedule ->
            CompactScheduleRow(
                schedule = schedule,
                isPendingRequest = schedule.id.toString() in pendingScheduleIds,
                onToggle = { enabled -> onToggleSchedule(schedule, enabled) },
                onDelete = { onDeleteSchedule(schedule.id, schedule.title) }
            )
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}
