package com.focusguard.app.feature.settings.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.focusguard.app.BuildConfig
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.settings.domain.OssLicensesCatalog

@Composable
fun AboutDialog(
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    var showLicenses by remember { mutableStateOf(false) }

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
                        .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showLicenses) {
                        IconButton(onClick = { showLicenses = false }) {
                            Icon(
                                painter = painterResource(id = FgIcons.ArrowBack),
                                contentDescription = stringResource(R.string.common_back),
                                tint = c.textPrimary
                            )
                        }
                    }
                    Text(
                        text = stringResource(if (showLicenses) R.string.about_oss_title else R.string.about_dialog_title),
                        color = c.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(id = FgIcons.Close),
                            contentDescription = stringResource(R.string.common_close),
                            tint = c.textSecondary
                        )
                    }
                }
                HorizontalDivider(color = c.divider)

                if (showLicenses) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(OssLicensesCatalog.entries, key = { it.name }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(r.tile),
                                color = c.surface2,
                                border = BorderStroke(1.dp, c.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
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
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(r.card),
                            color = c.surface2,
                            border = BorderStroke(1.dp, c.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    color = c.textPrimary,
                                    fontSize = 20.sp,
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
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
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
    }
}

@Composable
private fun AboutInfoBlock(title: String, body: String) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    Surface(
        shape = RoundedCornerShape(r.tile),
        color = c.surface2,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = c.textSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
        }
    }
}
