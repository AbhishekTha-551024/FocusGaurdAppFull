package com.focusguard.app.feature.home.ui.components
import androidx.compose.ui.res.painterResource
import com.focusguard.app.core.designsystem.icons.FgIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.designsystem.theme.*
import com.focusguard.app.core.model.AuthUser

/**
 * =========================================================================================
 * ARCHITECTURE COMPONENT: Top Navigation Header (Home Feature Presentation Layer)
 * =========================================================================================
 *
 * PURPOSE & RESPONSIBILITIES:
 * 1. App Identity & Status Anchor:
 *    - Renders the primary application logo, title ("FocusGuard"), and shield subtitle.
 *
 * 2. Deep Focus Session Quick-Trigger:
 *    - Features a high-contrast emerald "Focus" pill button that immediately invokes
 *      [onNavigateToFocus], launching the Deep Focus (#blockit) countdown setup.
 *
 * 3. Authentication & Cloud Security Shortcut:
 *    - Displays dynamic account indicator based on [AuthUser]:
 *      * Authenticated: Shows user initial avatar badge with green border.
 *      * Unauthenticated / Guest: Shows neutral account icon.
 *    - Clicking the avatar directly opens [onNavigateToSettings] where the user can manage
 *      cloud backup, partner invites, or sign-in status.
 * =========================================================================================
 */
@Composable
fun HomeHeader(
    authUser: AuthUser?,
    onNavigateToSettings: () -> Unit,
    onNavigateToFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FocusTheme.spacing.sm)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(c.surface2)
                    .border(1.dp, c.borderSubtle, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(id = com.focusguard.app.R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "FocusGuard",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = c.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Digital Wellbeing Shield",
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = c.textSecondary,
                    fontSize = 11.5.sp
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Google Account Indicator / Shortcut to Settings
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (authUser != null) c.accentSoft else c.surface2)
                    .border(
                        1.dp,
                        if (authUser != null) c.accentBorder else c.borderSubtle,
                        CircleShape
                    )
                    .clickable { onNavigateToSettings() },
                contentAlignment = Alignment.Center
            ) {
                if (authUser != null) {
                    Text(
                        text = authUser.displayInitial,
                        color = c.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                } else {
                    Icon(
                        painter = painterResource(id = FgIcons.Account),
                        contentDescription = "Account",
                        tint = c.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Focus Button
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = c.accentSoft,
                border = BorderStroke(1.dp, c.accentBorder),
                modifier = Modifier
                    .heightIn(min = FocusTheme.sizes.touchTargetMin)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onNavigateToFocus() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = FgIcons.LockClock),
                        contentDescription = "Deep Focus",
                        tint = c.accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Focus",
                        color = c.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    )
                }
            }
        }
    }
}
