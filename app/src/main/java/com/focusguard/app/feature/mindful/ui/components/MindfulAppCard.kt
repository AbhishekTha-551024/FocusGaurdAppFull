package com.focusguard.app.feature.mindful.ui.components

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.ui.components.AppIconView

@Composable
fun MindfulAppCard(
    app: AppInfo,
    isMindful: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.surface1,
        border = BorderStroke(1.dp, if (isMindful) c.accentBorder else c.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconView(packageName = app.packageName, size = 38.dp)
            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    color = c.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isMindful) "Breathing pause on launch" else app.packageName,
                    color = if (isMindful) c.accent else c.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = if (isMindful) "PAUSED" else "ADD",
                color = if (isMindful) c.accent else c.textMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
