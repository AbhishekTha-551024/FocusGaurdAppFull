package com.focusguard.app.feature.subscription.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme

@Composable
fun SettingsProBannerCard(
    isPro: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing

    val borderColor = if (isPro) c.success.copy(alpha = 0.5f) else c.accentBorder
    val containerBrush = if (isPro) {
        Brush.horizontalGradient(listOf(c.successSoft, c.surface1))
    } else {
        Brush.horizontalGradient(listOf(c.accentSoft, c.surface1))
    }

    Surface(
        shape = RoundedCornerShape(r.card),
        border = BorderStroke(1.2.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(r.card))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .background(containerBrush)
                .padding(horizontal = sp.lg, vertical = sp.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isPro) c.success.copy(alpha = 0.2f) else c.accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = if (isPro) FgIcons.VerifiedUser else FgIcons.Rocket),
                    contentDescription = null,
                    tint = if (isPro) c.success else c.accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (isPro) R.string.settings_pro_active_title
                            else R.string.settings_pro_banner_title
                        ),
                        color = c.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(r.pill),
                        color = if (isPro) c.success else c.accent
                    ) {
                        Text(
                            text = stringResource(R.string.settings_pro_badge),
                            color = if (isPro) c.onSuccess else c.onAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (isPro) R.string.settings_pro_active_subtitle
                        else R.string.settings_pro_banner_subtitle
                    ),
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                painter = painterResource(id = FgIcons.ChevronRight),
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
