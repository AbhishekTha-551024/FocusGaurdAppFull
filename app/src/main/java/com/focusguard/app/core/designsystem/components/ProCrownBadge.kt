package com.focusguard.app.core.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.focusguard.app.R

/**
 * Gold crown marking a Pro-only option. When [onClick] is set the badge gets a 48dp touch target
 * (accessibility minimum) while the crown itself stays [size].
 */
@Composable
fun ProCrownBadge(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    onClick: (() -> Unit)? = null
) {
    val description = stringResource(R.string.pro_crown_cd)
    val crown = @Composable {
        Image(
            painter = painterResource(id = R.drawable.ic_pro_crown),
            contentDescription = description,
            modifier = Modifier.size(size)
        )
    }
    if (onClick == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) { crown() }
    } else {
        Box(
            modifier = modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { crown() }
    }
}
