package com.focusguard.app.feature.schedules.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.database.entity.ScheduleEntity
import com.focusguard.app.feature.schedules.ui.ScheduleFormatters
import com.focusguard.app.ui.challenge.PendingRequestedBadge

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactScheduleRow(
    schedule: ScheduleEntity,
    isPendingRequest: Boolean = false,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val c = FocusTheme.colors
    val formattedSentence = remember(schedule.daysOfWeekMask, schedule.startMinuteOfDay, schedule.endMinuteOfDay) {
        "${ScheduleFormatters.formatDaysOfWeek(schedule.daysOfWeekMask)} · ${ScheduleFormatters.formatMinutes(schedule.startMinuteOfDay)} - ${ScheduleFormatters.formatMinutes(schedule.endMinuteOfDay)}"
    }

    val appScopeLabel = remember(schedule.packageName, schedule.appName) {
        when {
            schedule.packageName?.startsWith("ALLOWED:") == true -> {
                val count = schedule.packageName.removePrefix("ALLOWED:").split(",").filter { it.isNotBlank() }.size
                "Allowed $count essential apps"
            }
            schedule.appName != null -> schedule.appName
            else -> "All Distracting Apps"
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (schedule.isEnabled) c.warningSoft else c.surface1
        ),
        border = BorderStroke(
            1.dp,
            if (schedule.isEnabled) c.warning.copy(alpha = 0.4f) else c.borderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (schedule.isEnabled) c.warning.copy(alpha = 0.2f) else c.surface2),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Schedule),
                    contentDescription = null,
                    tint = if (schedule.isEnabled) c.warning else c.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${schedule.title} ($appScopeLabel)",
                        color = if (schedule.isEnabled) c.textPrimary else c.textSecondary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (isPendingRequest) {
                        PendingRequestedBadge(onClick = onDelete)
                    }
                }
                Text(
                    text = formattedSentence,
                    color = if (schedule.isEnabled) c.warning else c.textSecondary,
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )
            }

            Switch(
                checked = schedule.isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.scale(0.75f),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onWarning,
                    checkedTrackColor = c.warning,
                    uncheckedThumbColor = c.switchThumb,
                    uncheckedTrackColor = c.switchTrackOff
                )
            )

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Delete),
                    contentDescription = "Delete Schedule",
                    tint = c.danger,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
