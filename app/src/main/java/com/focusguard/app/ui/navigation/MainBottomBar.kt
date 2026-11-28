package com.focusguard.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.*

enum class MainTab(val title: String, @DrawableRes val icon: Int) {
    HOME("Home", FgIcons.Home),
    BLOCK("Block", FgIcons.Block),
    LIMITS("Limits", FgIcons.Hourglass),
    SETTINGS("Settings", FgIcons.Settings)
}

@Composable
fun MainBottomBar(
    currentTab: MainTab,
    isSessionActive: Boolean,
    onTabSelected: (MainTab) -> Unit
) {
    val c = FocusTheme.colors
    NavigationBar(
        containerColor = c.surface1,
        contentColor = c.textPrimary
    ) {
        MainTab.entries.forEach { tab ->
            val isSelected = currentTab == tab
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    if (tab == MainTab.HOME && isSessionActive) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = c.accent,
                                    contentColor = c.onAccent
                                ) {
                                    Text("ACTIVE", fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        ) {
                            Icon(painter = painterResource(id = tab.icon), contentDescription = tab.title)
                        }
                    } else {
                        Icon(painter = painterResource(id = tab.icon), contentDescription = tab.title)
                    }
                },
                label = {
                    Text(text = tab.title, fontSize = 12.sp)
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = c.accent,
                    selectedTextColor = c.accent,
                    unselectedIconColor = c.textMuted,
                    unselectedTextColor = c.textMuted,
                    indicatorColor = c.accentSoft
                )
            )
        }
    }
}
