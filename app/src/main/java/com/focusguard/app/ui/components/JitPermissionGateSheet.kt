package com.focusguard.app.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.model.FocusFeature
import com.focusguard.app.domain.model.GuardCapability
import com.focusguard.app.domain.model.PermissionGateResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JitPermissionGateSheet(
    uiState: JitGateUiState,
    viewModel: JitPermissionGateViewModel,
    onRestoredGrant: ((FocusFeature) -> Unit)? = null
) {
    val c = FocusTheme.colors
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.onResumeReEvaluate(onRestoredGrant)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResumeReEvaluate(onRestoredGrant)
    }

    if (!uiState.isVisible) return
    val result = uiState.result ?: return

    ModalBottomSheet(
        onDismissRequest = { viewModel.dismiss() },
        containerColor = c.surface1,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.jit_gate_title, uiState.featureLabel),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary
            )
            Text(
                text = stringResource(R.string.jit_gate_subtitle),
                fontSize = 13.sp,
                color = c.textSecondary
            )

            when (result) {
                is PermissionGateResult.BlockedByOs -> {
                    Text(text = result.reason, color = c.warning, fontSize = 13.sp)
                    TextButton(onClick = { viewModel.dismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.jit_not_now), color = c.textSecondary)
                    }
                }
                is PermissionGateResult.NeedsRationale -> {
                    CapabilityMissingList(result.missing)
                    if (GuardCapability.ACCESSIBILITY in result.missing) {
                        DisclosureCard(
                            title = stringResource(R.string.jit_a11y_disclosure_title),
                            body = stringResource(R.string.jit_a11y_disclosure_body)
                        )
                    }
                    Button(
                        onClick = { viewModel.acknowledgeRationale() },
                        colors = ButtonDefaults.buttonColors(containerColor = c.warning, contentColor = c.onWarning),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.jit_continue_to_settings), color = c.onWarning, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { viewModel.dismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.jit_not_now), color = c.textSecondary)
                    }
                }
                is PermissionGateResult.NeedsSettings -> {
                    CapabilityMissingList(result.missing)
                    if (result.showRestrictedSettingsHint) {
                        DisclosureCard(
                            title = stringResource(R.string.jit_restricted_settings_title),
                            body = stringResource(R.string.jit_restricted_settings_body)
                        )
                        OutlinedButton(
                            onClick = {
                                viewModel.onGrantRequested(GuardCapability.ACCESSIBILITY)
                                context.startActivity(viewModel.appInfoIntent())
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.jit_open_app_info), color = c.warning)
                        }
                    }
                    result.missing.forEach { cap ->
                        Button(
                            onClick = {
                                viewModel.onGrantRequested(cap)
                                if (cap == GuardCapability.NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    try {
                                        context.startActivity(viewModel.intentFor(cap))
                                    } catch (_: Exception) {
                                        context.startActivity(viewModel.appInfoIntent())
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.warning, contentColor = c.onWarning),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${stringResource(R.string.jit_grant_permission)}: ${capabilityTitle(cap)}",
                                color = c.onWarning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    TextButton(onClick = { viewModel.dismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.jit_not_now), color = c.textSecondary)
                    }
                }
                PermissionGateResult.Granted -> Unit
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CapabilityMissingList(missing: List<GuardCapability>) {
    val c = FocusTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        missing.forEach { cap ->
            Surface(color = c.surface2, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text = capabilityTitle(cap), fontWeight = FontWeight.SemiBold, color = c.textPrimary, fontSize = 14.sp)
                    Text(text = capabilityDesc(cap), color = c.textSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun DisclosureCard(title: String, body: String) {
    val c = FocusTheme.colors
    Surface(color = c.surface2, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = title, fontWeight = FontWeight.Bold, color = c.warning, fontSize = 13.sp)
            Text(text = body, color = c.textSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun capabilityTitle(cap: GuardCapability): String = when (cap) {
    GuardCapability.ACCESSIBILITY -> stringResource(R.string.jit_cap_accessibility_title)
    GuardCapability.OVERLAY -> stringResource(R.string.jit_cap_overlay_title)
    GuardCapability.USAGE_ACCESS -> stringResource(R.string.jit_cap_usage_title)
    GuardCapability.DEVICE_ADMIN -> stringResource(R.string.jit_cap_admin_title)
    GuardCapability.NOTIFICATIONS -> stringResource(R.string.jit_cap_notifications_title)
    GuardCapability.BATTERY_OPTIMIZATION,
    GuardCapability.OEM_BACKGROUND -> stringResource(R.string.jit_cap_battery_title)
}

@Composable
private fun capabilityDesc(cap: GuardCapability): String = when (cap) {
    GuardCapability.ACCESSIBILITY -> stringResource(R.string.jit_cap_accessibility_desc)
    GuardCapability.OVERLAY -> stringResource(R.string.jit_cap_overlay_desc)
    GuardCapability.USAGE_ACCESS -> stringResource(R.string.jit_cap_usage_desc)
    GuardCapability.DEVICE_ADMIN -> stringResource(R.string.jit_cap_admin_desc)
    GuardCapability.NOTIFICATIONS -> stringResource(R.string.jit_cap_notifications_desc)
    GuardCapability.BATTERY_OPTIMIZATION,
    GuardCapability.OEM_BACKGROUND -> stringResource(R.string.jit_cap_battery_desc)
}
