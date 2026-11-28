package com.focusguard.app.feature.auth.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

@Composable
fun AccountLoggedOutSection(
    isLoading: Boolean,
    onSignInWithGoogle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(c.accentSoft)
                    .border(1.dp, c.accentBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Account),
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(28.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Account & Cloud Security",
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Sign in to bind recovery codes, protect uninstall settings, and sync focus profiles.",
                    color = c.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        }

        // Sign in button
        Button(
            onClick = onSignInWithGoogle,
            enabled = !isLoading,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = c.surface2,
                contentColor = c.textPrimary
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, c.accentBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = c.accent,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text("Connecting...", fontSize = 13.sp, color = c.textPrimary)
            } else {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    modifier = Modifier.size(20.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "G",
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = Color(0xFF4285F4)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Sign in with Google",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary
                )
            }
        }
    }
}
