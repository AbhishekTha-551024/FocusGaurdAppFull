package com.focusguard.app.feature.settings.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.ui.challenge.PendingRequestedBadge

@Composable
fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    Text(
        text = title.uppercase(),
        color = c.textMuted,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = modifier.padding(start = 4.dp, bottom = 6.dp)
    )
}

/**
 * Grouped dark settings container inspired by calm dark utility sheets:
 * uniform 16dp card corners, crisp 1dp outer hairline, and internal row dividers.
 */
@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = FocusTheme.colors
    Surface(
        shape = RoundedCornerShape(FocusTheme.radii.card),
        color = c.surface1,
        border = BorderStroke(1.dp, c.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun SettingsGroupDivider() {
    HorizontalDivider(
        color = FocusTheme.colors.divider,
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    @DrawableRes leadingIcon: Int? = null,
    leadingTint: Color = FocusTheme.colors.accent,
    leadingBg: Color = FocusTheme.colors.accentSoft,
    trailingValue: String? = null,
    showBadgeDot: Boolean = false,
    isPendingRequested: Boolean = false,
    showChevron: Boolean = true
) {
    val c = FocusTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = FocusTheme.sizes.rowSingle)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(leadingBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = leadingIcon),
                    contentDescription = null,
                    tint = leadingTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                if (showBadgeDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(c.accent)
                    )
                }
                if (isPendingRequested) {
                    PendingRequestedBadge(
                        onClick = onClick,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = c.textSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                color = c.textMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        if (showChevron) {
            Icon(
                painter = painterResource(id = FgIcons.ChevronRight),
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    @DrawableRes leadingIcon: Int? = null,
    leadingTint: Color = FocusTheme.colors.accent,
    leadingBg: Color = FocusTheme.colors.accentSoft
) {
    val c = FocusTheme.colors
    val feedback = LocalFocusFeedback.current
    val view = LocalView.current
    val activeAccent by animateColorAsState(
        targetValue = if (checked) c.accent else c.switchTrackOff,
        animationSpec = FocusMotion.snapSpring(),
        label = "settingsSwitchTrack"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = FocusTheme.sizes.rowSingle)
            .clickable(role = Role.Switch) {
                val next = !checked
                feedback?.onToggleChange(next, view)
                onCheckedChange(next)
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(leadingBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = leadingIcon),
                    contentDescription = null,
                    tint = leadingTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = c.textSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                feedback?.onToggleChange(next, view)
                onCheckedChange(next)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.switchThumb,
                checkedTrackColor = activeAccent,
                uncheckedThumbColor = c.textPrimary,
                uncheckedTrackColor = activeAccent,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}
