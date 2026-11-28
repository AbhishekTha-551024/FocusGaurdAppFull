package com.focusguard.app.feature.settings.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme

@Composable
fun AboutFocusGuardSection(modifier: Modifier = Modifier) {
    val c = FocusTheme.colors
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        SettingsSectionHeader(title = stringResource(R.string.settings_section_about))
        SettingsGroupCard {
            SettingsActionRow(
                title = stringResource(R.string.settings_privacy_title),
                subtitle = stringResource(R.string.settings_privacy_summary),
                leadingIcon = Icons.Default.PrivacyTip,
                leadingTint = c.success,
                leadingBg = c.successSoft,
                onClick = { expanded = !expanded }
            )
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                    SettingsGroupDivider()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.settings_privacy_body),
                        color = c.textSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                }
            }
            SettingsGroupDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_version_label, "1.6.0"),
                subtitle = "On-device Clean Architecture · Obsidian UI",
                showChevron = false,
                onClick = { expanded = !expanded }
            )
        }
    }
}
