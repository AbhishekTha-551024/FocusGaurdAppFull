package com.focusguard.app.feature.settings.ui.subpages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.settings.domain.NoticeUnreadPolicy

@Composable
fun NoticeScreen(
    onBack: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    val notices = NoticeUnreadPolicy.bundledNotices

    SettingsSubPageScaffold(
        title = stringResource(R.string.notice_dialog_title),
        subtitle = stringResource(R.string.notice_dialog_subtitle),
        onBack = onBack
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(sp.lg),
            verticalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            items(notices, key = { it.id }) { item ->
                val (title, body) = noticeCopyFor(item.id)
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

@Composable
private fun noticeCopyFor(id: String): Pair<String, String> = when (id) {
    "notice_theme_icons" -> stringResource(R.string.notice_1_6_2_title) to stringResource(R.string.notice_1_6_2_body)
    "notice_dial_allowed" -> stringResource(R.string.notice_1_6_1_title) to stringResource(R.string.notice_1_6_1_body)
    else -> stringResource(R.string.notice_1_6_0_title) to stringResource(R.string.notice_1_6_0_body)
}
