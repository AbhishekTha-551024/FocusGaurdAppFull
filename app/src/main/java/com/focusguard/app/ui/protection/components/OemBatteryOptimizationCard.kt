package com.focusguard.app.ui.protection.components

import com.focusguard.app.core.designsystem.theme.FocusTheme

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.ui.theme.*
import com.focusguard.app.utils.OemCompatibility
import com.focusguard.app.utils.OemGuidanceProfile

@Composable
fun OemBatteryOptimizationCard(
    context: Context,
    profile: OemGuidanceProfile,
    isBatteryIgnored: Boolean,
    onBatteryStatusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface2),
        border = BorderStroke(
            1.dp,
            if (isBatteryIgnored) c.success.copy(alpha = 0.5f) else c.warning.copy(alpha = 0.4f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (isBatteryIgnored) c.successSoft else c.warningSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isBatteryIgnored) Icons.Default.Check else Icons.Default.PowerSettingsNew,
                        contentDescription = null,
                        tint = if (isBatteryIgnored) c.success else c.warning,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.batteryCardTitle,
                        color = c.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBatteryIgnored) "Unrestricted Battery Active ✓" else "Currently restricted by battery saver",
                        color = if (isBatteryIgnored) c.success else c.warning,
                        fontSize = 11.5.sp
                    )
                }
            }

            Text(
                text = profile.batteryCardDescription,
                color = c.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )

            Button(
                onClick = {
                    OemCompatibility.requestBatteryOptimizationExemption(context)
                    onBatteryStatusChanged(OemCompatibility.isBatteryOptimizationIgnored(context))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBatteryIgnored) c.accentBorder else c.success,
                    contentColor = if (isBatteryIgnored) c.success else c.onSuccess
                )
            ) {
                Text(
                    text = if (isBatteryIgnored) "Battery Exemption Active ✓" else "Allow Unrestricted Battery",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}
