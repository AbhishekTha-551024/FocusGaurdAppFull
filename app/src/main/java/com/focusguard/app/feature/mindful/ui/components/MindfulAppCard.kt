package com.focusguard.app.feature.mindful.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.ui.challenge.PendingRequestedBadge
import com.focusguard.app.ui.components.AppIconView

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MindfulAppCard(
    app: AppInfo,
    isMindful: Boolean,
    isPendingRequest: Boolean = false,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FocusTheme.colors
    val spacing = FocusTheme.spacing
    val sizes = FocusTheme.sizes
    Surface(
        shape = RoundedCornerShape(FocusTheme.radii.tile),
        color = colors.surface1,
        border = BorderStroke(sizes.borderHairline, if (isMindful) colors.accentBorder else colors.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = sizes.rowSingle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).heightIn(min = sizes.rowSingle)
                    .then(if (isMindful) Modifier else Modifier.clickable(role = Role.Button, onClick = onToggle))
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                AppIconView(packageName = app.packageName, size = sizes.iconLg + spacing.md)
                Column(Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs)
                    ) {
                        Text(
                            app.appName,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        if (isPendingRequest) {
                            PendingRequestedBadge(onClick = onToggle)
                        }
                    }
                    Text(
                        text = if (isMindful) {
                            stringResource(R.string.mindful_paused_app_subtitle)
                        } else {
                            app.packageName
                        },
                        color = if (isMindful) colors.accent else colors.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!isMindful) {
                    Icon(
                        painterResource(FgIcons.Add),
                        contentDescription = stringResource(R.string.mindful_app_add_action),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(sizes.iconSm)
                    )
                }
            }
            if (isMindful) {
                IconButton(onClick = onToggle, modifier = Modifier.size(sizes.touchTargetMin)) {
                    Icon(
                        painterResource(FgIcons.Close),
                        contentDescription = stringResource(R.string.mindful_app_remove_action, app.appName),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(sizes.iconSm)
                    )
                }
            }
        }
    }
}
