package com.focusguard.app.feature.session.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.policy.AllowedAppPreset
import com.focusguard.app.domain.policy.EssentialAppEntry

/**
 * Editable Allowed Apps picker shown before starting a Deep Focus session.
 * Displays locked essential apps (Dialer, Clock, Keyboard, FocusGuard, System UI),
 * quick presets, search, and all selectable apps sorted with selected apps first.
 */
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
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    val sz = FocusTheme.sizes

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(r.dialog),
            color = c.surface1,
            border = BorderStroke(sz.borderHairline, c.borderStrong),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(sp.xl)
            ) {
                AllowedAppsHeader(onDismiss = onDismiss)
                Spacer(Modifier.height(sp.md))

                if (essentialApps.isNotEmpty()) {
                    EssentialAppsChipsSection(essentialApps = essentialApps)
                    Spacer(Modifier.height(sp.md))
                }

                AllowedAppsPresetChips(onApplyPreset = onApplyPreset)
                Spacer(Modifier.height(sp.md))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(stringResource(R.string.allowed_apps_search_hint), color = c.textMuted, fontSize = 13.sp)
                    },
                    leadingIcon = {
                        Icon(painter = painterResource(id = FgIcons.Search), contentDescription = null, tint = c.textMuted, modifier = Modifier.size(sz.iconSm))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(r.tile),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.borderSubtle,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary,
                        focusedContainerColor = c.surface2,
                        unfocusedContainerColor = c.surface2
                    ),
                    singleLine = true
                )

                if (packedPackages.isEmpty()) {
                    Spacer(Modifier.height(sp.sm))
                    EmptySelectionEssentialsBanner()
                }

                Spacer(Modifier.height(sp.sm))
                if (availableApps.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.allowed_apps_no_search_results), color = c.textMuted, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                        items(availableApps, key = { it.packageName }) { app ->
                            val isSelected = packedPackages.contains(app.packageName.lowercase())
                            AllowedAppPickerRow(app = app, isSelected = isSelected, onToggle = { onTogglePackage(app.packageName) })
                        }
                    }
                }

                Spacer(Modifier.height(sp.md))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().heightIn(min = sz.touchTargetMin),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(r.tile)
                ) {
                    Text(stringResource(R.string.allowed_apps_done, packedPackages.size), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}
