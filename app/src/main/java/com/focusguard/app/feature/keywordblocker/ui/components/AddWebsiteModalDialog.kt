package com.focusguard.app.feature.keywordblocker.ui.components

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * AddWebsiteModalDialog.kt - Add Website / Keyword Input Modal Dialog
 * Provides input field with domain/keyword validation, suggestion chips,
 * and friction confirmation dialog before blocking.
 */
@Composable
fun AddWebsiteModalDialog(
    input: String,
    errorMessage: String?,
    onInputChange: (String) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    val suggestions = listOf("reddit.com", "twitter.com", "instagram.com", "facebook.com", "twitch.tv", "netflix.com", "discord.com")
    var showConfirmDialog by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = c.surface1),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, c.accentBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DialogHeader(onDismiss = onDismiss)

                Text(
                    text = "Enter a website domain or search query to block it across Chrome, Firefox, Brave, and Samsung Internet.",
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    placeholder = { Text("e.g. reddit.com or reels", color = c.textMuted, fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.surface2,
                        unfocusedContainerColor = c.surface2,
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.borderSubtle,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (input.trim().length >= 2) showConfirmDialog = true
                    })
                )

                if (errorMessage != null) {
                    Text(text = errorMessage, color = c.danger, fontSize = 12.sp)
                }

                SuggestionsSection(
                    suggestions = suggestions,
                    onSelect = onInputChange
                )

                ActionButtons(
                    input = input,
                    onDismiss = onDismiss,
                    onConfirmed = { showConfirmDialog = true }
                )
            }
        }

        if (showConfirmDialog) {
            ConfirmBlockKeywordDialog(
                keyword = input.trim(),
                onConfirm = {
                    showConfirmDialog = false
                    onAdd()
                },
                onDismiss = { showConfirmDialog = false }
            )
        }
    }
}

@Composable
private fun DialogHeader(onDismiss: () -> Unit) {
    val c = FocusTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Block Website / Keyword",
            color = c.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = c.textSecondary)
        }
    }
}

@Composable
private fun SuggestionsSection(
    suggestions: List<String>,
    onSelect: (String) -> Unit
) {
    val c = FocusTheme.colors
    Text(
        text = "QUICK SUGGESTIONS",
        color = c.textMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        suggestions.take(3).forEach { domain ->
            SuggestionChip(
                onClick = { onSelect(domain) },
                label = { Text(domain, fontSize = 11.sp, color = c.accent) },
                colors = SuggestionChipDefaults.suggestionChipColors(containerColor = c.surface2),
                border = SuggestionChipDefaults.suggestionChipBorder(
                    enabled = true,
                    borderColor = c.accentBorder
                )
            )
        }
    }
}

@Composable
private fun ActionButtons(
    input: String,
    onDismiss: () -> Unit,
    onConfirmed: () -> Unit
) {
    val c = FocusTheme.colors
    val isValid = input.trim().length >= 2
    var isSubmitting by remember { mutableStateOf(false) }
    LaunchedEffect(input) { isSubmitting = false }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).height(44.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Cancel", color = c.textSecondary)
        }

        Button(
            onClick = {
                if (!isSubmitting && isValid) {
                    isSubmitting = true
                    onConfirmed()
                }
            },
            enabled = isValid && !isSubmitting,
            modifier = Modifier.weight(1f).height(44.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text("Block", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun ConfirmBlockKeywordDialog(
    keyword: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    var isSubmitting by remember { mutableStateOf(false) }
    LaunchedEffect(keyword) { isSubmitting = false }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text("Block Keyword?", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Any webpage, website URL, or browser search containing \"$keyword\" will be blocked immediately across all browsers.",
                    color = c.textPrimary,
                    fontSize = 13.sp
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.accentSoft,
                    border = androidx.compose.foundation.BorderStroke(0.8.dp, c.accentBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Friction Protection: Removing or unblocking this keyword later will require completing your Accountability Challenge.",
                        color = c.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "Do you want to confirm blocking \"$keyword\"?",
                    color = c.textSecondary,
                    fontSize = 12.sp
                )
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
                Text("Confirm Block", fontWeight = FontWeight.Bold)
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
