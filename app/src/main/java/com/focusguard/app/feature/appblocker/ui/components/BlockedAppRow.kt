package com.focusguard.app.feature.appblocker.ui.components

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.ui.challenge.PendingRequestedBadge
import com.focusguard.app.ui.components.AppIconView

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockedAppRow(
    app: AppInfo,
    isPendingRequest: Boolean = false,
    onUnblock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface1),
        border = androidx.compose.foundation.BorderStroke(1.dp, c.accentBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconView(packageName = app.packageName, size = 44.dp)

            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = app.appName,
                        color = c.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (app.isAutoBlockedNewInstall) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .clip(RoundedCornerShape(4.dp))
                                .background(c.warningSoft)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "AUTO-BLOCKED",
                                color = c.warning,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isPendingRequest) {
                        PendingRequestedBadge(onClick = onUnblock)
                    }
                }
                Text(
                    text = if (app.isAutoBlockedNewInstall) "Newly installed · Auto-blocked" else "Shield active · Tap to unblock",
                    color = if (app.isAutoBlockedNewInstall) c.warning else c.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            OutlinedButton(
                onClick = onUnblock,
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, c.danger.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.danger),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text("Unblock", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
