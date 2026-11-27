package com.focusguard.app.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.focusguard.app.core.designsystem.theme.Amber400
import com.focusguard.app.core.designsystem.theme.Forest800
import com.focusguard.app.core.designsystem.theme.White60
import com.focusguard.app.core.designsystem.theme.White90
import com.focusguard.app.receiver.FocusGuardDeviceAdminReceiver
import com.focusguard.app.utils.AccessibilityStatusChecker

/**
 * Shared arming gate for Uninstall Protection.
 * Verifies the three permissions required for uninstall protection (Accessibility Service,
 * Display Over Other Apps, and Device Admin) and opens the duration picker once granted.
 */
@Composable
fun UninstallProtectionArmingGate(
    onArm: (days: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var missingRequirement by remember { mutableStateOf(findMissingRequirement(context)) }

    LifecycleResumeEffect(Unit) {
        missingRequirement = findMissingRequirement(context)
        onPauseOrDispose { }
    }

    val missing = missingRequirement
    if (missing == null) {
        UninstallProtectionDurationDialog(
            onConfirm = onArm,
            onDismiss = onDismiss
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                    text = "Permission Required",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "$missing must remain enabled before arming Uninstall Protection.",
                    color = White90,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("OK", color = Amber400, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = White60)
                }
            },
            containerColor = Forest800,
            shape = RoundedCornerShape(18.dp)
        )
    }
}

private fun findMissingRequirement(context: Context): String? = when {
    !AccessibilityStatusChecker.isAccessibilityActive(context) -> "Accessibility Service"
    !Settings.canDrawOverlays(context) -> "Display Over Other Apps permission"
    !FocusGuardDeviceAdminReceiver.isDeviceAdminActive(context) -> "Device Admin"
    else -> null
}
