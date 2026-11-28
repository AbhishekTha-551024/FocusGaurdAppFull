package com.focusguard.app.feature.settings.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme

@Composable
fun EmergencySupportSection(
    onOpenSupportCodeDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        SettingsSectionHeader(title = stringResource(R.string.settings_section_support))
        SettingsGroupCard {
            SettingsActionRow(
                title = stringResource(R.string.settings_row_support_passcode),
                subtitle = stringResource(R.string.settings_row_support_subtitle),
                leadingIcon = FgIcons.Key,
                leadingTint = c.accent,
                leadingBg = c.accentSoft,
                onClick = onOpenSupportCodeDialog
            )
        }
    }
}
