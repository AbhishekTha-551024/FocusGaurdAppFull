package com.focusguard.app.feature.session.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.ui.components.AppIconView

/**
 * Editable "Allowed apps" summary row shown before starting a Deep Focus session.
 * The entire row and its Edit affordance open the Allowed Apps picker.
 */
@Composable
fun SuitcasePreviewRow(
    packedPackages: Set<String>,
    onOpenPacking: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    val sz = FocusTheme.sizes

    val countSummary = when (packedPackages.size) {
        0 -> stringResource(R.string.allowed_apps_essentials_only)
        1 -> stringResource(R.string.allowed_apps_count_one)
        else -> stringResource(R.string.allowed_apps_count_many, packedPackages.size)
    }
    val rowA11y = stringResource(R.string.allowed_apps_row_cd, countSummary)

    Surface(
        shape = RoundedCornerShape(r.card),
        color = c.surface1,
        border = BorderStroke(sz.borderHairline, c.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = sz.rowCompact)
            .clip(RoundedCornerShape(r.card))
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = rowA11y
            }
            .clickable { onOpenPacking() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = sp.lg, vertical = sp.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            StackedAllowedAppIcons(packedPackages = packedPackages)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.allowed_apps_title),
                    color = c.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = countSummary,
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(r.pill),
                color = c.accentSoft,
                border = BorderStroke(sz.borderHairline, c.accentBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = sp.md, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.allowed_apps_edit),
                        color = c.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StackedAllowedAppIcons(packedPackages: Set<String>) {
    val c = FocusTheme.colors
    val ordered = packedPackages.toList()
    if (ordered.isEmpty()) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(c.accentSoft)
                .border(1.dp, c.accentBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(18.dp)
            )
        }
        return
    }

    val visible = ordered.take(3)
    val overflow = ordered.size - visible.size
    val overlapOffset = (-10).dp

    Row(verticalAlignment = Alignment.CenterVertically) {
        visible.forEachIndexed { index, pkg ->
            Box(
                modifier = Modifier
                    .offset(x = overlapOffset * index)
                    .zIndex((visible.size - index).toFloat())
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.surface2)
                    .border(1.5.dp, c.surface1, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                AppIconView(packageName = pkg, size = 26.dp)
            }
        }
        if (overflow > 0) {
            Box(
                modifier = Modifier
                    .offset(x = overlapOffset * visible.size)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(c.surface3)
                    .border(1.5.dp, c.surface1, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$overflow",
                    color = c.textPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
