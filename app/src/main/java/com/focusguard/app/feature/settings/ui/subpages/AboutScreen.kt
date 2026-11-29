package com.focusguard.app.feature.settings.ui.subpages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.BuildConfig
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.settings.domain.OssLicensesCatalog

@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    var showLicenses by rememberSaveable { mutableStateOf(false) }

    SettingsSubPageScaffold(
        title = stringResource(if (showLicenses) R.string.about_oss_title else R.string.about_dialog_title),
        onBack = {
            if (showLicenses) showLicenses = false else onBack()
        }
    ) { padding ->
        if (showLicenses) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(sp.lg),
                verticalArrangement = Arrangement.spacedBy(sp.md)
            ) {
                items(OssLicensesCatalog.entries, key = { it.name }) { entry ->
                    Surface(
                        shape = RoundedCornerShape(r.tile),
                        color = c.surface1,
                        border = BorderStroke(1.dp, c.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(sp.md),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(entry.name, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(entry.license, color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Text(entry.summary, color = c.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(sp.lg),
                verticalArrangement = Arrangement.spacedBy(sp.md)
            ) {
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
                            text = stringResource(R.string.app_name),
                            color = c.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(
                                R.string.about_app_version_format,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE
                            ),
                            color = c.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.about_mission_body),
                            color = c.textSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                    }
                }

                AboutInfoBlock(
                    title = stringResource(R.string.about_privacy_policy_label),
                    body = stringResource(R.string.about_privacy_policy_value)
                )
                AboutInfoBlock(
                    title = stringResource(R.string.about_terms_label),
                    body = stringResource(R.string.about_terms_value)
                )
                AboutInfoBlock(
                    title = stringResource(R.string.about_credits_label),
                    body = stringResource(R.string.about_credits_body)
                )

                Button(
                    onClick = { showLicenses = true },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(r.tile),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = FgIcons.Code),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.about_oss_button),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutInfoBlock(title: String, body: String) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    Surface(
        shape = RoundedCornerShape(r.tile),
        color = c.surface1,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(sp.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = c.textSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
        }
    }
}
