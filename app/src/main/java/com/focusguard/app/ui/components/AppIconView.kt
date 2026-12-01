package com.focusguard.app.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.focusguard.app.utils.AppIconLoaderEntryPoint
import dagger.hilt.android.EntryPointAccessors

@Composable
fun AppIconView(
    packageName: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val c = FocusTheme.colors
    val applicationContext = LocalContext.current.applicationContext
    val iconLoader = remember(applicationContext) {
        EntryPointAccessors.fromApplication(applicationContext, AppIconLoaderEntryPoint::class.java).appIconLoader()
    }
    val iconSize = size * 0.82f
    val iconSizePx = with(LocalDensity.current) { iconSize.roundToPx().coerceAtLeast(1) }
    var iconBitmap by remember(packageName, iconSizePx, iconLoader) {
        mutableStateOf(iconLoader.getCachedIcon(packageName, iconSizePx))
    }

    if (iconBitmap == null) {
        LaunchedEffect(packageName, iconSizePx, iconLoader) {
            val bmp = iconLoader.loadIcon(packageName, iconSizePx)
            if (bmp != null) {
                iconBitmap = bmp
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2),
        contentAlignment = Alignment.Center
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.size(iconSize)
            )
        } else {
            Icon(
                painter = painterResource(id = FgIcons.Android),
                contentDescription = null,
                tint = c.textSecondary,
                modifier = Modifier.size(size * 0.6f)
            )
        }
    }
}
