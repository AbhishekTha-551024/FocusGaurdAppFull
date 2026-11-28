package com.focusguard.app.feature.settings.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.settings.domain.FaqEntry
import com.focusguard.app.feature.settings.domain.FaqSearchPolicy
import com.focusguard.app.ui.components.SearchField

@Composable
fun FaqDialog(
    onDismiss: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val reducedMotion = rememberReducedMotion()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(FaqSearchPolicy.CATEGORY_ALL) }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val allEntries = rememberFaqEntries()
    val filtered = remember(allEntries, query, selectedCategory) {
        FaqSearchPolicy.filter(allEntries, query, selectedCategory)
    }

    val categories = listOf(
        FaqSearchPolicy.CATEGORY_ALL to stringResource(R.string.faq_cat_all),
        "permissions" to stringResource(R.string.faq_cat_permissions),
        "protection" to stringResource(R.string.faq_cat_protection),
        "deep_focus" to stringResource(R.string.faq_cat_deep_focus),
        "schedules" to stringResource(R.string.faq_cat_schedules),
        "privacy" to stringResource(R.string.faq_cat_privacy),
        "troubleshooting" to stringResource(R.string.faq_cat_troubleshooting)
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(r.dialog)),
            color = c.surface1,
            border = BorderStroke(1.dp, c.borderSubtle),
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.faq_dialog_title),
                        color = c.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(id = FgIcons.Close),
                            contentDescription = stringResource(R.string.common_close),
                            tint = c.textSecondary
                        )
                    }
                }

                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholderText = stringResource(R.string.faq_search_placeholder),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(Modifier.height(10.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories, key = { it.first }) { (key, label) ->
                        val active = key == selectedCategory
                        FilterChip(
                            selected = active,
                            onClick = { selectedCategory = key },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = c.divider)

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(id = FgIcons.Search),
                                contentDescription = null,
                                tint = c.textMuted,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.faq_empty_title),
                                color = c.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.faq_empty_subtitle),
                                color = c.textSecondary,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                } else {
                    val animMs = if (reducedMotion) 0 else FocusMotion.FAST_MS
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { entry ->
                            val isExpanded = expandedId == entry.id
                            Surface(
                                shape = RoundedCornerShape(r.card),
                                color = c.surface2,
                                border = BorderStroke(1.dp, if (isExpanded) c.accentBorder else c.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(r.card))
                                    .clickable { expandedId = if (isExpanded) null else entry.id }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = entry.question,
                                            color = c.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            painter = painterResource(id = if (isExpanded) FgIcons.ChevronUp else FgIcons.ChevronDown),
                                            contentDescription = null,
                                            tint = if (isExpanded) c.accent else c.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    AnimatedVisibility(
                                        visible = isExpanded,
                                        enter = expandVertically(tween(animMs)) + fadeIn(tween(animMs)),
                                        exit = shrinkVertically(tween(animMs)) + fadeOut(tween(animMs))
                                    ) {
                                        Column {
                                            Spacer(Modifier.height(10.dp))
                                            HorizontalDivider(color = c.divider)
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                text = entry.answer,
                                                color = c.textSecondary,
                                                fontSize = 13.sp,
                                                lineHeight = 19.sp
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
}

@Composable
private fun rememberFaqEntries(): List<FaqEntry> = listOf(
    FaqEntry("q1", "permissions", stringResource(R.string.faq_q1), stringResource(R.string.faq_a1)),
    FaqEntry("q2", "protection", stringResource(R.string.faq_q2), stringResource(R.string.faq_a2)),
    FaqEntry("q3", "deep_focus", stringResource(R.string.faq_q3), stringResource(R.string.faq_a3)),
    FaqEntry("q4", "deep_focus", stringResource(R.string.faq_q4), stringResource(R.string.faq_a4)),
    FaqEntry("q5", "schedules", stringResource(R.string.faq_q5), stringResource(R.string.faq_a5)),
    FaqEntry("q6", "privacy", stringResource(R.string.faq_q6), stringResource(R.string.faq_a6)),
    FaqEntry("q7", "troubleshooting", stringResource(R.string.faq_q7), stringResource(R.string.faq_a7)),
    FaqEntry("q8", "troubleshooting", stringResource(R.string.faq_q8), stringResource(R.string.faq_a8))
)
