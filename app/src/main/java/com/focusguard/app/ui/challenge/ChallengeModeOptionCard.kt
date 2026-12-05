package com.focusguard.app.ui.challenge

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.designsystem.components.ProCrownBadge
import com.focusguard.app.core.designsystem.theme.FocusTheme

@Composable
internal fun ChallengeModeOptionCard(
    selected: Boolean,
    enabled: Boolean = true,
    title: String,
    badgeText: String,
    description: String,
    accentColor: Color,
    accentSoftColor: Color,
    badgeTextColor: Color = accentColor,
    badgeBackgroundColor: Color = accentSoftColor,
    proLocked: Boolean = false,
    onClick: () -> Unit
) {
    val c = FocusTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accentSoftColor else c.surface2,
        border = BorderStroke(1.dp, if (selected) accentColor else c.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RadioButton(
                    selected = selected,
                    onClick = onClick,
                    enabled = enabled,
                    colors = RadioButtonDefaults.colors(
                        selectedColor = accentColor,
                        unselectedColor = if (enabled) c.textSecondary else c.textDisabled
                    )
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        color = if (enabled) c.textPrimary else c.textSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                    Surface(shape = RoundedCornerShape(4.dp), color = badgeBackgroundColor) {
                        Text(
                            text = badgeText,
                            color = badgeTextColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (proLocked) ProCrownBadge(size = 16.dp)
                }
            }
            Text(
                text = description,
                color = c.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(start = 44.dp)
            )
        }
    }
}
