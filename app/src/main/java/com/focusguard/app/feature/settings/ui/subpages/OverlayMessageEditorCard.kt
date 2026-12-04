package com.focusguard.app.feature.settings.ui.subpages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.policy.OverlayMessagePolicy

@Composable
fun OverlayMessageEditorCard(
    draft: String,
    savedMessage: String,
    isPro: Boolean = true,
    onDraftChange: (String) -> Unit,
    onSaveMessage: (String) -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    val validation = OverlayMessagePolicy.validate(draft)
    val suggestions = listOf(
        stringResource(R.string.overlay_suggestion_focus_worth),
        stringResource(R.string.overlay_suggestion_breathe),
        stringResource(R.string.overlay_suggestion_future_self),
        stringResource(R.string.overlay_suggestion_discipline),
        stringResource(R.string.overlay_suggestion_reflect)
    )
    val isDirty = draft.trim() != savedMessage.trim()
    val isValidToSave = validation is OverlayMessagePolicy.Result.Valid || validation is OverlayMessagePolicy.Result.Blank

    Surface(
        shape = RoundedCornerShape(r.card),
        color = c.surface1,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            Text(
                text = stringResource(R.string.overlay_custom_message_title),
                color = c.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.overlay_custom_message_subtitle),
                color = c.textSecondary,
                fontSize = 12.5.sp,
                lineHeight = 17.sp
            )

            OutlinedTextField(
                value = draft,
                onValueChange = { incoming ->
                    if (OverlayMessagePolicy.characterCount(incoming) <= OverlayMessagePolicy.MAX_LENGTH) {
                        onDraftChange(incoming)
                    }
                },
                label = { Text(stringResource(R.string.overlay_custom_message_label)) },
                placeholder = { Text(stringResource(R.string.overlay_custom_message_hint)) },
                minLines = 2,
                maxLines = 4,
                isError = validation is OverlayMessagePolicy.Result.TooShort || validation is OverlayMessagePolicy.Result.TooLong,
                trailingIcon = {
                    if (draft.isNotEmpty()) {
                        IconButton(onClick = {
                            onDraftChange("")
                            onSaveMessage("")
                        }) {
                            Icon(
                                painter = painterResource(id = FgIcons.Close),
                                contentDescription = stringResource(R.string.common_clear),
                                tint = c.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val errorText = when (validation) {
                            is OverlayMessagePolicy.Result.TooShort ->
                                stringResource(R.string.overlay_custom_message_too_short, validation.min)
                            is OverlayMessagePolicy.Result.TooLong ->
                                stringResource(R.string.overlay_custom_message_too_long, validation.max)
                            else -> ""
                        }
                        Text(
                            text = errorText,
                            color = if (errorText.isNotEmpty()) c.danger else c.textMuted,
                            fontSize = 11.5.sp
                        )
                        Text(
                            text = "${OverlayMessagePolicy.characterCount(draft)} / ${OverlayMessagePolicy.MAX_LENGTH}",
                            color = c.textMuted,
                            fontSize = 11.5.sp
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = stringResource(R.string.overlay_suggestions_label),
                color = c.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEach { chipText ->
                    SuggestionChip(
                        onClick = {
                            onDraftChange(chipText)
                            if (isPro) onSaveMessage(chipText)
                        },
                        label = {
                            Text(
                                text = chipText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            if (isDirty) {
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = { onSaveMessage(draft) },
                    enabled = isValidToSave,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.accent,
                        contentColor = c.onAccent
                    ),
                    shape = RoundedCornerShape(r.tile),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (!isPro && draft.isNotBlank()) R.string.overlay_save_apply_pro_cta
                            else R.string.overlay_save_message_cta
                        ),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
