package com.focusguard.app.feature.auth.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AccountSignOutConfirmDialog(
    show: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!show) return
    val c = FocusTheme.colors
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Sign Out of Google?", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Text(
                "Signing out will disconnect your cloud session. Local focus rules and protections will remain active on this device.",
                color = c.textSecondary,
                fontSize = 13.sp
            )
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
                colors = ButtonDefaults.buttonColors(containerColor = c.dangerFill, contentColor = c.onDanger)
            ) {
                Text("Sign Out", color = c.onDanger, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
        containerColor = c.surface1,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun AccountSignOutLockedDialog(
    show: Boolean,
    reason: String?,
    onDismiss: () -> Unit
) {
    if (!show) return
    val c = FocusTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Lock),
                    contentDescription = null,
                    tint = c.danger,
                    modifier = Modifier.size(20.dp)
                )
                Text("Sign Out Protected", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Text(
                text = reason ?: "Cannot log out while Uninstall Protection is active. You must complete the challenge to turn off Uninstall Protection first.",
                color = c.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = c.surface2, contentColor = c.textPrimary)
            ) {
                Text("Understood", color = c.textPrimary, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = c.surface1,
        shape = RoundedCornerShape(16.dp)
    )
}
