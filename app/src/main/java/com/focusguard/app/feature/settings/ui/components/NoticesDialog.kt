package com.focusguard.app.feature.settings.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.focusguard.app.feature.settings.domain.NoticeUnreadPolicy

@Composable
fun NoticesDialog(
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val notices = NoticeUnreadPolicy.bundledNotices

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
                            text = stringResource(R.string.notice_dialog_title),
                            color = c.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.notice_dialog_subtitle),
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

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(notices, key = { it.id }) { item ->
                        val (title, body) = noticeCopyFor(item.id)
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(r.pill),
                                        color = c.accentSoft,
                                        border = BorderStroke(1.dp, c.accentBorder)
                                    ) {
                                        Text(
                                            text = "v${item.version}",
                                            color = c.accent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = item.dateLabel,
                                        color = c.textMuted,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Text(
                                    text = title,
                                    color = c.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = body,
                                    color = c.textSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun noticeCopyFor(id: String): Pair<String, String> = when (id) {
    "notice_theme_icons" -> stringResource(R.string.notice_1_6_2_title) to stringResource(R.string.notice_1_6_2_body)
    "notice_dial_allowed" -> stringResource(R.string.notice_1_6_1_title) to stringResource(R.string.notice_1_6_1_body)
    else -> stringResource(R.string.notice_1_6_0_title) to stringResource(R.string.notice_1_6_0_body)
}
