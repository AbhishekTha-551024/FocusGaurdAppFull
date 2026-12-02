package com.focusguard.app.feature.timelimits.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.BorderStroke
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
import com.focusguard.app.feature.timelimits.ui.AppTimeLimitUiModel
import com.focusguard.app.ui.challenge.PendingRequestedBadge
import com.focusguard.app.ui.components.AppIconView

/** Active time cap list row displaying usage progress, limit pill, and delete/pending actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactTimeLimitRow(
    model: AppTimeLimitUiModel,
    isPendingRequest: Boolean = false,
    onDelete: () -> Unit
) {
    val c = FocusTheme.colors
    val denom = maxOf(1, model.dailyLimitMinutes)
    val progress = (model.usedMinutesToday.toFloat() / denom.toFloat()).coerceIn(0f, 1f)
    val isOverLimit = model.usedMinutesToday >= model.dailyLimitMinutes

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isOverLimit) c.dangerSoft else c.surface1
        ),
        border = BorderStroke(
            1.dp,
            if (isOverLimit) c.danger.copy(alpha = 0.6f) else c.borderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppIconView(packageName = model.appInfo.packageName, size = 36.dp)

                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = model.appInfo.appName,
                            color = c.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        if (isPendingRequest) {
                            PendingRequestedBadge(onClick = onDelete)
                        }
                    }
                    Text(
                        text = "${model.usedMinutesToday}m used of ${model.dailyLimitMinutes}m cap",
                        color = if (isOverLimit) c.danger else c.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = c.surface2,
                    border = BorderStroke(1.dp, c.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = FgIcons.Lock),
                            contentDescription = null,
                            tint = c.textMuted,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "${model.dailyLimitMinutes}m",
                            color = c.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = FgIcons.Delete),
                        contentDescription = "Delete Daily Limit",
                        tint = c.danger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = if (isOverLimit) c.danger else c.accent,
                trackColor = c.surface2
            )
        }
    }
}
