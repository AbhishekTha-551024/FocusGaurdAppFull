package com.focusguard.app.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

fun Modifier.focusPageBackground(): Modifier = composed {
    background(FocusTheme.colors.background)
}
