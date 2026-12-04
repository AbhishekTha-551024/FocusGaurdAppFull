package com.focusguard.app.ui.protection.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.utils.OemCompatibility
import com.focusguard.app.utils.OemGuidanceProfile

@Composable
fun OemGuidanceAutostartCard(
    context: Context,
    profile: OemGuidanceProfile,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface1),
        border = BorderStroke(1.dp, c.warning.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(c.warningSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = FgIcons.Rocket),
                        contentDescription = null,
                        tint = c.warning,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = if (profile.hasResolvableOemScreen) {
                        "Step 2: ${profile.shortName} Autostart & Battery"
                    } else {
                        "Step 2: Configure Background Settings"
                    },
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "Detected: ${profile.displayName}",
                color = c.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                profile.autostartInstructions.forEach { step ->
                    Text(
                        text = step,
                        color = c.textPrimary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Button(
                onClick = { OemCompatibility.openAutostartSettings(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.warning, contentColor = c.onAccent)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Launch),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (profile.hasResolvableOemScreen) "Open ${profile.shortName} Autostart / Battery" else "Open App Settings",
                    fontWeight = FontWeight.Bold
                )
            }

            if (profile.hasResolvableOemScreen) {
                OutlinedButton(
                    onClick = { OemCompatibility.openAppDetailsSettings(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, c.warning.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = c.textPrimary)
                ) {
                    Icon(
                        painter = painterResource(id = FgIcons.Launch),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Open App Info (Battery / Restricted Settings)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
