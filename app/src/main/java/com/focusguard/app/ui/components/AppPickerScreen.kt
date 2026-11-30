package com.focusguard.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.AppInfo

@Composable
fun <T> AppPickerScreen(
    title: String,
    subtitle: String,
    query: String,
    entries: List<T>,
    entryKey: (T) -> String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    emptyMessage: String = stringResource(R.string.shared_app_picker_empty),
    listHeader: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {},
    row: @Composable (T) -> Unit
) {
    val c = FocusTheme.colors
    val spacing = FocusTheme.spacing
    Surface(modifier = Modifier.fillMaxSize(), color = c.background) {
        Column(Modifier.fillMaxSize().padding(horizontal = spacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(FocusTheme.sizes.touchTargetMin)
                ) {
                    Icon(
                        painterResource(FgIcons.ArrowBack),
                        contentDescription = stringResource(R.string.shared_app_picker_back),
                        tint = c.textPrimary
                    )
                }
                Column(Modifier.weight(1f).padding(start = spacing.sm)) {
                    Text(title, color = c.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
            SearchField(query, onQueryChange, placeholderText = stringResource(R.string.allowed_apps_search_hint))
            HorizontalDivider(Modifier.padding(top = spacing.sm), color = c.divider)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                item(contentType = "header") { listHeader() }
                if (entries.isEmpty()) {
                    item { Text(emptyMessage, color = c.textSecondary, style = MaterialTheme.typography.bodyMedium) }
                }
                items(entries, key = entryKey, contentType = { "app" }) { row(it) }
            }
            footer()
        }
    }
}

@Composable
fun AppPickerRow(
    app: AppInfo,
    onClick: () -> Unit,
    subtitle: String? = null,
    selected: Boolean? = null,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit = {}
) {
    val c = FocusTheme.colors
    val spacing = FocusTheme.spacing
    val sizes = FocusTheme.sizes
    val checked = selected == true
    val interaction = if (selected == null) {
        Modifier
    } else {
        Modifier.toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
    }
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().then(interaction)
                .heightIn(min = sizes.touchTargetMin).padding(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            AppIconView(packageName = app.packageName, size = sizes.iconLg)
            Column(Modifier.weight(1f)) {
                val textColor = if (enabled) c.textPrimary else c.textSecondary
                Text(app.appName, color = textColor, style = MaterialTheme.typography.bodyMedium)
                subtitle?.let { Text(it, color = c.textSecondary, style = MaterialTheme.typography.bodySmall) }
            }
            if (selected != null) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    enabled = enabled,
                    colors = CheckboxDefaults.colors(checkedColor = c.accent, checkmarkColor = c.onAccent)
                )
            }
            trailing()
        }
    }
    val shape = RoundedCornerShape(FocusTheme.radii.card)
    val color = if (checked) c.accentSoft else c.surface1
    val border = BorderStroke(sizes.borderHairline, if (checked) c.accentBorder else c.borderSubtle)
    if (selected == null) {
        Surface(onClick = onClick, enabled = enabled, shape = shape, color = color, border = border, content = content)
    } else {
        Surface(shape = shape, color = color, border = border, content = content)
    }
}

@Composable
fun AppPickerAction(label: String) {
    val c = FocusTheme.colors
    Surface(shape = RoundedCornerShape(FocusTheme.radii.sm), color = c.accent, contentColor = c.onAccent) {
        Text(label, Modifier.padding(FocusTheme.spacing.sm), style = MaterialTheme.typography.labelMedium)
    }
}
