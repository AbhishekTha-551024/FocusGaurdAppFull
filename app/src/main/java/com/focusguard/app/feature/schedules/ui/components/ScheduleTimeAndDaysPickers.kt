package com.focusguard.app.feature.schedules.ui.components

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.feature.schedules.ui.ScheduleFormatters

@Composable
fun SchedulePresetsRow(
    onSelectPreset: (String, Int, Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Quick Presets:", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = c.surface2,
                border = BorderStroke(1.dp, c.borderSubtle),
                modifier = Modifier.weight(1f).clickable { onSelectPreset("Deep Work", 9 * 60, 17 * 60, 31) }
            ) {
                Text("Deep Work", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp), maxLines = 1)
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = c.surface2,
                border = BorderStroke(1.dp, c.borderSubtle),
                modifier = Modifier.weight(1f).clickable { onSelectPreset("Night Sleep", 22 * 60 + 30, 6 * 60 + 30, 127) }
            ) {
                Text("Night Sleep", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp), maxLines = 1)
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = c.surface2,
                border = BorderStroke(1.dp, c.borderSubtle),
                modifier = Modifier.weight(1f).clickable { onSelectPreset("Digital Detox", 8 * 60, 20 * 60, 96) }
            ) {
                Text("Detox", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp), maxLines = 1)
            }
        }
    }
}

@Composable
fun ScheduleDaysSelector(
    daysMask: Int,
    onToggleDay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Active Days:", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val days = listOf("M" to 1, "Tu" to 2, "W" to 4, "Th" to 8, "F" to 16, "Sa" to 32, "Su" to 64)
            days.forEach { (label, bit) ->
                val isSelected = (daysMask and bit) != 0
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) c.accent else c.surface2)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) c.accentBorder else c.borderSubtle,
                            shape = CircleShape
                        )
                        .clickable { onToggleDay(bit) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = label, color = if (isSelected) c.onAccent else c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun ScheduleTimeWindowSelector(
    startMinuteOfDay: Int,
    endMinuteOfDay: Int,
    onOpenStartPicker: () -> Unit,
    onOpenEndPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Time Window (Tap to change):", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = c.surface2,
                border = BorderStroke(1.2.dp, c.accentBorder),
                modifier = Modifier.weight(1f).clickable { onOpenStartPicker() }
            ) {
                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Start Time", color = c.textSecondary, fontSize = 10.sp)
                    Text(ScheduleFormatters.formatMinutes(startMinuteOfDay), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            Text("→", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = c.surface2,
                border = BorderStroke(1.2.dp, c.accentBorder),
                modifier = Modifier.weight(1f).clickable { onOpenEndPicker() }
            ) {
                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("End Time", color = c.textSecondary, fontSize = 10.sp)
                    Text(ScheduleFormatters.formatMinutes(endMinuteOfDay), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}
