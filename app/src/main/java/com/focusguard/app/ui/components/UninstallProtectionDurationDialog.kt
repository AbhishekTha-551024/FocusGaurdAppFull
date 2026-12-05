package com.focusguard.app.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusguard.app.core.designsystem.theme.*
import com.focusguard.app.core.designsystem.components.ProCrownBadge
import com.focusguard.app.domain.policy.ProFeatureGatePolicy
import com.focusguard.app.ui.pro.LocalProAccess
import androidx.compose.ui.res.stringResource
import com.focusguard.app.R

@Composable
fun UninstallProtectionDurationDialog(
    onConfirm: (days: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    val pro = LocalProAccess.current
    var daysText by remember { mutableStateOf("") }
    val parsedDays = daysText.toIntOrNull()
    val validation = if (parsedDays != null) {
        com.focusguard.app.core.common.validator.InputValidator.validateUninstallDays(parsedDays)
    } else null
    val isValid = validation is com.focusguard.app.core.common.validator.ValidationResult.Valid
    // Only a valid duration can be upsold: values above the global maximum stay invalid for Pro too.
    val needsPro = isValid && parsedDays != null && ProFeatureGatePolicy.requiresProForUninstallDays(pro.isPro, parsedDays)
    val errorMessage = when (validation) {
        is com.focusguard.app.core.common.validator.ValidationResult.Invalid -> validation.error.message
        else -> null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.7f))
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = c.surface1),
                border = androidx.compose.foundation.BorderStroke(1.dp, c.danger.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(c.dangerSoft)
                            .border(1.dp, c.danger.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = FgIcons.Lock),
                            contentDescription = null,
                            tint = c.danger,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Lock Duration",
                            color = c.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = "How many days should uninstall protection stay locked?\nRemoving it early requires completing the Accountability Challenge.",
                            color = c.textSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }

                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = daysText,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() } && input.length <= 2) daysText = input
                            },
                            label = { Text("Days (1 – 30)", color = c.textSecondary) },
                            placeholder = { Text("e.g. 14", color = c.textMuted) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = daysText.isNotEmpty() && !isValid,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary,
                                focusedBorderColor = c.danger,
                                unfocusedBorderColor = c.borderStrong,
                                errorBorderColor = c.warning
                            )
                        )
                        if (!pro.isPro) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 4.dp)) {
                                ProCrownBadge(size = 14.dp)
                                Text(stringResource(R.string.pro_uninstall_free_hint), color = c.textSecondary, fontSize = 11.5.sp)
                            }
                        }
                        if (daysText.isNotEmpty() && errorMessage != null) {
                            Text(
                                text = errorMessage,
                                color = c.warning,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        var isSubmitting by remember { mutableStateOf(false) }
                        LaunchedEffect(daysText) { isSubmitting = false }
                        Button(
                            onClick = {
                                if (needsPro) {
                                    onDismiss(); pro.openUpgrade()
                                } else if (!isSubmitting) {
                                    isSubmitting = true
                                    parsedDays?.let { onConfirm(it) }
                                }
                            },
                            enabled = isValid && !isSubmitting,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.dangerFill,
                                contentColor = c.onDanger,
                                disabledContainerColor = c.surface2,
                                disabledContentColor = c.textDisabled
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            if (needsPro) ProCrownBadge(size = 17.dp) else Icon(
                                painter = painterResource(id = FgIcons.Lock),
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    needsPro -> stringResource(R.string.pro_uninstall_unlock_cta, parsedDays ?: 0)
                                    isValid -> "Lock for $parsedDays Days"
                                    else -> "Enter Days"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancel", color = c.textSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
