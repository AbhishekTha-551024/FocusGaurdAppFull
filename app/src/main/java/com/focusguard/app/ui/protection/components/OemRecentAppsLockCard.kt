package com.focusguard.app.ui.protection.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OemRecentAppsLockCard(modifier: Modifier = Modifier) {
    val c = FocusTheme.colors
    var showRecentAppsGuide by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = c.accentSoft,
        border = BorderStroke(1.dp, c.accentBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Lock),
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Optional Bonus: Lock in Recent Apps",
                    color = c.accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { showRecentAppsGuide = !showRecentAppsGuide },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = if (showRecentAppsGuide) "Hide" else "How?",
                        color = c.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            AnimatedVisibility(visible = showRecentAppsGuide) {
                Text(
                    text = "Open Recent Apps, tap or long-press the FocusGuard card, and select Lock/Pin so tapping 'Clear All' keeps FocusGuard running.",
                    color = c.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}
