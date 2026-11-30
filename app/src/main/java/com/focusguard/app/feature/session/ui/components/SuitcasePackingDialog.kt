package com.focusguard.app.feature.session.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.policy.AllowedAppPreset
import com.focusguard.app.domain.policy.AllowedAppsPolicy
import com.focusguard.app.domain.policy.EssentialAppEntry
import com.focusguard.app.ui.components.AppPickerRow
import com.focusguard.app.ui.components.AppPickerScreen

@Composable
fun SuitcasePackingDialog(
    availableApps: List<AppInfo>,
    essentialApps: List<EssentialAppEntry>,
    packedPackages: Set<String>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onTogglePackage: (String) -> Unit,
    onApplyPreset: (AllowedAppPreset) -> Unit,
    onDismiss: () -> Unit
) {
    val maxApps = AllowedAppsPolicy.MAX_USER_APPS
    val c = FocusTheme.colors
    val spacing = FocusTheme.spacing
    Box(Modifier.fillMaxSize().background(c.background).safeDrawingPadding().imePadding()) {
        AppPickerScreen(
            title = stringResource(R.string.allowed_apps_picker_title),
            subtitle = stringResource(R.string.allowed_apps_picker_count, packedPackages.size, maxApps),
            query = searchQuery,
            entries = availableApps,
            entryKey = { it.packageName },
            onQueryChange = onSearchQueryChange,
            onBack = onDismiss,
            emptyMessage = stringResource(R.string.allowed_apps_no_search_results),
            listHeader = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    if (essentialApps.isNotEmpty()) EssentialAppsChipsSection(essentialApps)
                    AllowedAppsPresetChips(onApplyPreset)
                    if (packedPackages.isEmpty()) EmptySelectionEssentialsBanner()
                }
            },
            footer = {
                if (packedPackages.size >= maxApps) {
                    Text(
                        stringResource(R.string.allowed_apps_picker_at_limit, maxApps),
                        modifier = Modifier.padding(vertical = spacing.sm)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        color = c.textPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().padding(bottom = spacing.sm)
                        .heightIn(min = FocusTheme.sizes.touchTargetMin),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent)
                ) {
                    Text(stringResource(R.string.allowed_apps_done, packedPackages.size))
                }
            }
        ) { app ->
            AppPickerRow(
                app = app,
                selected = app.packageName.lowercase() in packedPackages,
                enabled = AllowedAppsPolicy.canSelect(packedPackages, app.packageName),
                onClick = { onTogglePackage(app.packageName) }
            )
        }
    }
}
