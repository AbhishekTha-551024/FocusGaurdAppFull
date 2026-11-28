package com.focusguard.app.feature.settings.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme

@Composable
fun CopyrightReportDialog(
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(r.dialog)),
            color = c.surface1,
            border = BorderStroke(1.dp, c.borderSubtle),
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.copyright_dialog_title),
                            color = c.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.copyright_dialog_subtitle),
                            color = c.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(id = FgIcons.Close),
                            contentDescription = stringResource(R.string.common_close),
                            tint = c.textSecondary
                        )
                    }
                }
                HorizontalDivider(color = c.divider)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(r.tile),
                        color = c.warningSoft,
                        border = BorderStroke(1.dp, c.warning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.copyright_placeholder_banner),
                            color = c.textPrimary,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    LegalSectionCard(
                        title = stringResource(R.string.copyright_contact_label),
                        body = stringResource(R.string.copyright_contact_value)
                    )
                    LegalSectionCard(
                        title = stringResource(R.string.copyright_requirements_label),
                        body = stringResource(R.string.copyright_requirements_body)
                    )
                    LegalSectionCard(
                        title = stringResource(R.string.copyright_process_label),
                        body = stringResource(R.string.copyright_process_body)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegalSectionCard(title: String, body: String) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    Surface(
        shape = RoundedCornerShape(r.card),
        color = c.surface2,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                color = c.textSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
        }
    }
}
