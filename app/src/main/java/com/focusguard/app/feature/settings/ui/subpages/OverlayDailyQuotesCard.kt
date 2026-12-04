package com.focusguard.app.feature.settings.ui.subpages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.model.QuoteCategory
import com.focusguard.app.domain.policy.ProFeatureGatePolicy
import com.focusguard.app.feature.settings.ui.components.SettingsGroupCard
import com.focusguard.app.feature.settings.ui.components.SettingsGroupDivider
import com.focusguard.app.feature.settings.ui.components.SettingsSectionHeader
import com.focusguard.app.feature.settings.ui.components.SettingsToggleRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverlayDailyQuotesCard(
    enabled: Boolean,
    selectedCategory: QuoteCategory,
    savedCount: Int,
    isPro: Boolean = true,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectCategory: (QuoteCategory) -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    var showCategorySheet by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSectionHeader(title = stringResource(R.string.overlay_daily_quotes_section))
        SettingsGroupCard {
            SettingsToggleRow(
                title = stringResource(R.string.overlay_daily_quotes_title),
                subtitle = stringResource(R.string.overlay_daily_quotes_subtitle),
                leadingIcon = FgIcons.Mindful,
                leadingTint = c.accent,
                leadingBg = c.accentSoft,
                checked = enabled,
                onCheckedChange = onToggleEnabled
            )

            AnimatedVisibility(visible = enabled) {
                Column {
                    SettingsGroupDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCategorySheet = true }
                            .padding(horizontal = sp.md, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.overlay_daily_quotes_category_label),
                            color = c.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = c.surface2,
                            border = BorderStroke(1.dp, c.borderStrong)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = categoryBadgeLabel(selectedCategory, savedCount),
                                    color = c.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    painter = painterResource(id = FgIcons.ChevronDown),
                                    contentDescription = null,
                                    tint = c.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCategorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var draftCategory by remember(selectedCategory) { mutableStateOf(selectedCategory) }

        ModalBottomSheet(
            onDismissRequest = { showCategorySheet = false },
            sheetState = sheetState,
            containerColor = c.surface1,
            contentColor = c.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sp.lg, vertical = sp.sm),
                verticalArrangement = Arrangement.spacedBy(sp.md)
            ) {
                Text(
                    text = stringResource(R.string.overlay_daily_quotes_sheet_title),
                    color = c.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                val rows = QuoteCategory.entries.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { category ->
                                val isSelected = draftCategory == category
                                Surface(
                                    shape = RoundedCornerShape(r.tile),
                                    color = if (isSelected) c.accent else c.surface2,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) c.accent else c.borderSubtle
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { draftCategory = category }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = categoryBadgeLabel(category, savedCount),
                                            color = if (isSelected) c.onAccent else c.textPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (!isPro && ProFeatureGatePolicy.isQuoteCategoryPro(category)) {
                                            Surface(
                                                shape = RoundedCornerShape(r.pill),
                                                color = if (isSelected) c.onAccent.copy(alpha = 0.2f) else c.accentSoft
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.settings_pro_badge),
                                                    color = if (isSelected) c.onAccent else c.accent,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onSelectCategory(draftCategory)
                        showCategorySheet = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.accent,
                        contentColor = c.onAccent
                    ),
                    shape = RoundedCornerShape(r.tile),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = stringResource(R.string.overlay_daily_quotes_save_category),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(sp.md))
            }
        }
    }
}

private fun categoryBadgeLabel(category: QuoteCategory, savedCount: Int): String = when (category) {
    QuoteCategory.SAVED -> "${category.displayName} ($savedCount)"
    else -> category.displayName
}
