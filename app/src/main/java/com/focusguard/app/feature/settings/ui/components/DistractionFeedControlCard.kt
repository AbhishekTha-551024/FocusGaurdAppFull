package com.focusguard.app.feature.settings.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.*

@Composable
fun DistractionFeedControlCard(
    isInstagramReelsBlocked: Boolean = false,
    onToggleInstagramReels: (Boolean) -> Unit = {},
    isFacebookReelsBlocked: Boolean = false,
    onToggleFacebookReels: (Boolean) -> Unit = {},
    isYouTubeShortsBlocked: Boolean = false,
    onToggleYouTubeShorts: (Boolean) -> Unit = {},
    isAutoBlockEnabled: Boolean = false,
    onToggleAutoBlock: (Boolean) -> Unit = {},
    isIncognitoBlocked: Boolean = false,
    onToggleIncognito: (Boolean) -> Unit = {},
    isBlockUnsupportedBrowsers: Boolean = false,
    onToggleBlockUnsupportedBrowsers: (Boolean) -> Unit = {},
    isAdultContentBlocked: Boolean = false,
    onToggleAdultContent: (Boolean) -> Unit = {},
    showExactMatchedWord: Boolean = false,
    onToggleShowExactMatchedWord: (Boolean) -> Unit = {},
    pendingFeedDisableIds: Set<String> = emptySet()
) {
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogMessage by remember { mutableStateOf<String?>(null) }
    val c = FocusTheme.colors

    Box(modifier = Modifier.fillMaxWidth()) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = c.surface1),
            border = BorderStroke(1.2.dp, c.accentBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 15.dp, bottom = 4.dp, start = 12.dp, end = 12.dp)
            ) {
                DistractionSettingRow(
                    title = "Block Instagram Reels",
                    isChecked = isInstagramReelsBlocked,
                    onCheckedChange = onToggleInstagramReels,
                    disableRequested = "instagram" in pendingFeedDisableIds,
                    onInfoClick = {
                        infoDialogTitle = "Block Instagram Reels"
                        infoDialogMessage = "Blocks full-screen algorithmic Instagram Reels specifically! Normal feed posts, profiles, and Direct Messages (DMs) stay fully accessible."
                    }
                )
                HorizontalDivider(color = c.divider, thickness = 0.8.dp)
                DistractionSettingRow(
                    title = "Block Facebook Reels",
                    isChecked = isFacebookReelsBlocked,
                    onCheckedChange = onToggleFacebookReels,
                    disableRequested = "facebook" in pendingFeedDisableIds,
                    onInfoClick = {
                        infoDialogTitle = "Block Facebook Reels"
                        infoDialogMessage = "Blocks algorithmic Facebook Reels and short video players specifically! Normal news feed, groups, and Messenger stay fully accessible."
                    }
                )
                HorizontalDivider(color = c.divider, thickness = 0.8.dp)
                DistractionSettingRow(
                    title = "Block YouTube Shorts",
                    isChecked = isYouTubeShortsBlocked,
                    onCheckedChange = onToggleYouTubeShorts,
                    disableRequested = "youtube" in pendingFeedDisableIds,
                    onInfoClick = {
                        infoDialogTitle = "Block YouTube Shorts"
                        infoDialogMessage = "Blocks algorithmic YouTube Shorts specifically. Regular video watch pages, search, and subscriptions stay fully accessible!"
                    }
                )
                HorizontalDivider(color = c.divider, thickness = 0.8.dp)
                DistractionSettingRow(
                    title = "Auto-block newly installed apps",
                    isChecked = isAutoBlockEnabled,
                    onCheckedChange = onToggleAutoBlock,
                    disableRequested = "auto_block" in pendingFeedDisableIds,
                    onInfoClick = {
                        infoDialogTitle = "Auto-Block Newly Installed Apps"
                        infoDialogMessage = "Any new apps downloaded from Google Play or APK are automatically placed in Pending Review & blocked by default, preventing bypass downloads."
                    }
                )
                HorizontalDivider(color = c.divider, thickness = 0.8.dp)
                DistractionSettingRow(
                    title = "Block Incognito & Private Mode",
                    isChecked = isIncognitoBlocked,
                    onCheckedChange = onToggleIncognito,
                    disableRequested = "incognito" in pendingFeedDisableIds,
                    onInfoClick = {
                        infoDialogTitle = "Block Incognito & Private Tabs"
                        infoDialogMessage = "Prevents opening private browsing tabs and Secret mode across Chrome, Firefox, Edge, Brave, and Samsung Internet to eliminate loophole browsing."
                    }
                )
                HorizontalDivider(color = c.divider, thickness = 0.8.dp)
                DistractionSettingRow(
                    title = "Block Unsupported Browsers",
                    isChecked = isBlockUnsupportedBrowsers,
                    onCheckedChange = onToggleBlockUnsupportedBrowsers,
                    disableRequested = "unsupported_browsers" in pendingFeedDisableIds,
                    onInfoClick = {
                        infoDialogTitle = "Block Unsupported Browsers"
                        infoDialogMessage = "Blocks obscure, unverified, or proxy browsers where URL keyword filtering can be bypassed. Permitted safe browsers: Chrome, Firefox, Brave, Opera, DuckDuckGo, Vivaldi, Spin Safe Browser, Ecosia, Free Adblocker Browser, 1DM, Web Video Cast, Edge, and Samsung Internet."
                    }
                )
                HorizontalDivider(color = c.divider, thickness = 0.8.dp)
                DistractionSettingRow(
                    title = "Strict Adult Content & Search Shield",
                    isChecked = isAdultContentBlocked,
                    onCheckedChange = onToggleAdultContent,
                    disableRequested = "adult_content" in pendingFeedDisableIds,
                    onInfoClick = {
                        infoDialogTitle = "Adult Content Shield"
                        infoDialogMessage = "On-device adult URL, search, and page protection:\n\n" +
                            "• URL & Wrapper Shield: Matches curated adult domains/TLDs locally and unwraps AMP, Cache, Translate, and redirect links across supported browsers.\n\n" +
                            "• Local Search & Screen Screening: Detects explicit searches, autocomplete suggestions, voice queries, and YouTube metadata (including spacing, leetspeak, homoglyph, and Hinglish obfuscations) using hashed rules without logging or storing typed text.\n\n" +
                            "• Privacy Boundary: Excludes passwords, PINs, OTPs, messaging apps, and banking inputs."
                    }
                )
                HorizontalDivider(color = c.divider, thickness = 0.8.dp)
                val exactWordTitle = stringResource(R.string.show_exact_matched_word_title)
                val exactWordInfo = stringResource(R.string.show_exact_matched_word_info_body)
                DistractionSettingRow(
                    title = exactWordTitle,
                    isChecked = showExactMatchedWord,
                    onCheckedChange = onToggleShowExactMatchedWord,
                    onInfoClick = {
                        infoDialogTitle = exactWordTitle
                        infoDialogMessage = exactWordInfo
                    }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(topStart = 10.dp, topEnd = 4.dp, bottomEnd = 10.dp, bottomStart = 4.dp),
            color = c.surface2,
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, c.borderSubtle),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Block),
                    contentDescription = null,
                    tint = c.textPrimary,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "Distraction feed control",
                    color = c.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.2.sp
                )
            }
        }
    }

    if (infoDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            title = {
                Text(infoDialogTitle ?: "", color = c.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(infoDialogMessage ?: "", color = c.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            },
            confirmButton = {
                TextButton(onClick = { infoDialogTitle = null }) {
                    Text("Got It", color = c.accent, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = c.surface1,
            shape = RoundedCornerShape(18.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DistractionSettingRow(
    title: String,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onInfoClick: () -> Unit,
    disableRequested: Boolean = false
) {
    val c = FocusTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(FocusTheme.spacing.sm)
        ) {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            if (disableRequested) {
                Surface(
                    onClick = { onCheckedChange(false) },
                    shape = RoundedCornerShape(FocusTheme.radii.pill),
                    color = c.dangerSoft,
                    contentColor = c.danger
                ) {
                    Text(
                        text = stringResource(R.string.delay_challenge_requested_badge),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(
                            horizontal = FocusTheme.spacing.sm,
                            vertical = FocusTheme.spacing.xxs
                        )
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Switch(
                checked = isChecked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.scale(0.78f),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onAccent,
                    checkedTrackColor = c.accent,
                    uncheckedThumbColor = c.switchThumb,
                    uncheckedTrackColor = c.switchTrackOff
                )
            )

            IconButton(
                onClick = onInfoClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Info),
                    contentDescription = "Info",
                    tint = c.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
