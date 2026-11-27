package com.focusguard.app.overlay.standard

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.BlockSeverity
import com.focusguard.app.domain.model.LocalizedText

internal val Navy950 = Color(0xFF07140D)
internal val Navy900 = Color(0xFF0B1F15)
internal val Navy800 = Color(0xFF0E2419)
internal val Indigo400 = Color(0xFF22C55E)
internal val Purple400 = Color(0xFF4ADE80)
internal val Amber400 = Color(0xFFFBBF24)
internal val Rose400 = Color(0xFFFB7185)
internal val White90 = Color(0xE6FFFFFF)
internal val White60 = Color(0x99FFFFFF)
internal val White40 = Color(0x66FFFFFF)

data class OverlayPreset(
    val id: Int,
    val name: String,
    val gradient: List<Color>
)

val OVERLAY_PRESETS = listOf(
    OverlayPreset(0, "Dark Gradient", listOf(Navy950, Navy900, Navy950)),
    OverlayPreset(1, "Deep Space", listOf(Color(0xFF020818), Color(0xFF0D1B4B), Color(0xFF07112E))),
    OverlayPreset(2, "Mountain", listOf(Color(0xFF0A1F0F), Color(0xFF1B3A2F), Color(0xFF0A1F0F))),
    OverlayPreset(3, "Minimal Dark", listOf(Color(0xFF000000), Color(0xFF0F0F0F), Color(0xFF000000))),
    OverlayPreset(4, "Neon Calm", listOf(Color(0xFF0D0D1A), Color(0xFF150D2E), Color(0xFF0D0D1A)))
)

@Composable
internal fun LocalizedText.resolve(): String =
    if (args.isEmpty()) stringResource(resId) else stringResource(resId, *args.toTypedArray())

internal fun resolveAccentColor(severity: BlockSeverity): Color = when (severity) {
    BlockSeverity.PROTECTION -> Rose400
    BlockSeverity.CONTENT -> Rose400
    BlockSeverity.LIMIT -> Amber400
    BlockSeverity.LOCKDOWN -> Amber400
    BlockSeverity.PREVIEW -> Indigo400
}

internal fun resolveSeverityIcon(reason: BlockReason): ImageVector = when (reason) {
    is BlockReason.UninstallProtection,
    is BlockReason.DeviceAdminDeactivation,
    is BlockReason.AccessibilityDisableAttempt,
    is BlockReason.AntiCloner -> Icons.Default.Security
    is BlockReason.SettingsTamper,
    is BlockReason.DeepFocusOrLockdown -> Icons.Default.Lock
    is BlockReason.KeywordDetected,
    is BlockReason.AdultSite,
    is BlockReason.UnsupportedBrowser -> Icons.Default.Language
    is BlockReason.IncognitoBlocked -> Icons.Default.VisibilityOff
    is BlockReason.ReelsOrShortsBlocked -> Icons.Default.PlayCircle
    is BlockReason.ScheduleBlock -> Icons.Default.Schedule
    is BlockReason.TimeLimitReached,
    is BlockReason.MindfulPause,
    is BlockReason.MindfulAllowanceEnded -> Icons.Default.HourglassTop
    is BlockReason.HardBlockedApp,
    is BlockReason.NewAppInstallBlock,
    BlockReason.OverlayPreview -> Icons.Default.Block
}

@Composable
internal fun CountdownRing(
    secondsLeft: Int,
    progressProvider: () -> Float,
    accentColor: Color
) {
    Box(
        modifier = Modifier.size(152.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 10.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = Color(0x22FFFFFF),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * progressProvider(),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (secondsLeft > 0) "$secondsLeft" else "✓",
                color = Color.White,
                fontSize = if (secondsLeft > 0) 44.sp else 48.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = stringResource(
                    if (secondsLeft > 0) R.string.block_countdown_seconds_label
                    else R.string.block_countdown_completed_label
                ),
                color = if (secondsLeft > 0) White40 else accentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
        }
    }
}

@Composable
internal fun BlockExitButton(
    enabled: Boolean,
    label: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (enabled) accentColor else accentColor.copy(alpha = 0.18f),
            disabledContainerColor = Color.White.copy(alpha = 0.08f),
            contentColor = Color.White,
            disabledContentColor = White40
        ),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (enabled) accentColor else Color.White.copy(alpha = 0.2f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth(0.78f)
            .height(50.dp)
    ) {
        Icon(
            imageVector = if (enabled) Icons.Default.CheckCircle else Icons.Default.Lock,
            contentDescription = null,
            tint = if (enabled) Color.White else White40,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            color = if (enabled) Color.White else White40,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
    }
}

@Composable
internal fun BlockSecondaryActionButton(
    label: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.dp, White40),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth(0.78f)
            .height(44.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = null,
            tint = White90,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = White90,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )
    }
}

@Composable
internal fun BreathingDots(accentColor: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "breathing")
    val alpha1 by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "dot1"
    )
    val alpha2 by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800, delayMillis = 200), RepeatMode.Reverse),
        label = "dot2"
    )
    val alpha3 by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800, delayMillis = 400), RepeatMode.Reverse),
        label = "dot3"
    )

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(alpha1, alpha2, alpha3).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = alpha))
            )
        }
    }
}
