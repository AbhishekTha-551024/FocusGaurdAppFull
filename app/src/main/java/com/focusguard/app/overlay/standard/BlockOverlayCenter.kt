package com.focusguard.app.overlay.standard
import com.focusguard.app.core.designsystem.icons.FgIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.annotation.DrawableRes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.model.BlockOverlayModel

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * Center stack of the block overlay showing WHAT was blocked, rationale,
 * and an expandable "Why am I seeing this?" structured details card.
 * Respects OverlayAppearance controls (showMessage, showDetails).
 */
@Composable
internal fun BlockOverlayCenter(
    revision: Long,
    model: BlockOverlayModel,
    accentColor: Color,
    @DrawableRes icon: Int,
    secondsLeft: Int,
    progressProvider: () -> Float,
    compact: Boolean
) {
    var detailsExpanded by remember(revision) { mutableStateOf(false) }
    val c = FocusTheme.colors
    val titleText = model.title.resolve()
    val summaryText = model.summary.resolve()
    val quote = model.appearance.dailyQuote
    val isQuoteMode = model.appearance.dailyQuotesEnabled && quote != null
    val fullA11yDescription = if (isQuoteMode) "$titleText. ${quote!!.text}" else "$titleText. $summaryText"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
        modifier = Modifier.semantics {
            contentDescription = fullA11yDescription
        }
    ) {
        // Category & App Indicator Pill
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = accentColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = model.categoryLabel.resolve(),
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.6.sp
                )
            }
        }

        if (isQuoteMode) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Text(
                    text = quote!!.category.displayName.uppercase(),
                    color = accentColor.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = quote.text,
                    color = c.textPrimary,
                    fontSize = if (compact) 20.sp else 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    lineHeight = if (compact) 28.sp else 33.sp
                )
            }
        } else {
            CountdownRing(
                secondsLeft = secondsLeft,
                progressProvider = progressProvider,
                accentColor = accentColor
            )

            // Block Message (Title + Summary) - conditionally rendered per appearance policy
            if (model.appearance.showMessage) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = titleText,
                        color = c.textPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        lineHeight = 27.sp
                    )

                    Text(
                        text = summaryText,
                        color = c.textSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                }
            }

            // Expandable "Why am I seeing this?" - conditionally rendered per appearance policy
            if (model.appearance.showDetails && model.detailLines.isNotEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clickable { detailsExpanded = !detailsExpanded }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (detailsExpanded) R.string.block_hide_details
                            else R.string.block_why_seeing_this
                        ),
                        color = c.textMuted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        painter = painterResource(id = if (detailsExpanded) FgIcons.ChevronUp else FgIcons.ChevronDown),
                        contentDescription = null,
                        tint = c.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                AnimatedVisibility(
                    visible = detailsExpanded,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.surface1,
                        border = BorderStroke(1.dp, c.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            model.detailLines.forEachIndexed { index, line ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = c.divider,
                                        thickness = 0.5.dp
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = line.label.resolve(),
                                        color = c.textMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                    Text(
                                        text = line.value.resolve(),
                                        color = c.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}
