package com.focusguard.app.feature.settings.ui.subpages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme

@Composable
fun CopyrightReportScreen(
    onBack: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing

    SettingsSubPageScaffold(
        title = stringResource(R.string.copyright_dialog_title),
        subtitle = stringResource(R.string.copyright_dialog_subtitle),
        onBack = onBack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(sp.lg),
            verticalArrangement = Arrangement.spacedBy(sp.md)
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
                    modifier = Modifier.padding(sp.md)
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

@Composable
private fun LegalSectionCard(title: String, body: String) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    Surface(
        shape = RoundedCornerShape(r.card),
        color = c.surface1,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.lg),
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
