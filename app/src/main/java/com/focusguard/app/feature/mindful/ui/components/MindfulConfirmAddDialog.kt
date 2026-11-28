package com.focusguard.app.feature.mindful.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.AppInfo

@Composable
fun MindfulConfirmAddDialog(
    app: AppInfo,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Mindful),
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Add to Mindful Apps?",
                    color = c.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "When you open ${app.appName}, FocusGuard will introduce an intentional breathing pause, ask your conscious reason, and set a time allowance before granting access.",
                    color = c.textPrimary,
                    fontSize = 13.sp
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.accentSoft,
                    border = BorderStroke(0.8.dp, c.accentBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Mindful Intention: Helps you break dopamine loops and pause before opening habitually.",
                        color = c.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "Do you want to add ${app.appName} to Mindful Pause?",
                    color = c.textMuted,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            var isSubmitting by remember { mutableStateOf(false) }
            Button(
                onClick = {
                    if (!isSubmitting) {
                        isSubmitting = true
                        onConfirm()
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = c.accent,
                    contentColor = c.onAccent
                )
            ) {
                Text("Add to Mindful", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textMuted)
            }
        },
        containerColor = c.surface1,
        shape = RoundedCornerShape(18.dp)
    )
}
