package com.focusguard.app.feature.session.ui.components
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.feature.session.ui.SessionUiState
import com.focusguard.app.feature.session.ui.SessionDialerLauncher
import com.focusguard.app.ui.components.AppIconView
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun ActiveSessionHudCard(
    sessionState: SessionUiState,
    availableApps: List<AppInfo>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val c = FocusTheme.colors

    var currentRemainingMillis by remember(sessionState.endTimeMillis) {
        mutableLongStateOf((sessionState.endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L))
    }

    LaunchedEffect(sessionState.endTimeMillis) {
        while (true) {
            val remaining = (sessionState.endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            currentRemainingMillis = remaining
            if (remaining <= 0L) break
            val delayMillis = 1000L - (System.currentTimeMillis() % 1000L)
            delay(if (delayMillis <= 0L) 1000L else delayMillis)
        }
    }

    val totalMillis = (sessionState.totalMinutes * 60_000L).coerceAtLeast(1L)
    val progress = (currentRemainingMillis.toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 800),
        label = "hud_progress"
    )

    val seconds = (currentRemainingMillis / 1000) % 60
    val minutes = (currentRemainingMillis / (1000 * 60)) % 60
    val hours = currentRemainingMillis / (1000 * 60 * 60)

    val formattedTime = if (hours > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    val packedAppInfos = remember(sessionState.packedPackages, availableApps) {
        val set = sessionState.packedPackages.map { it.lowercase() }.toSet()
        availableApps.filter { set.contains(it.packageName.lowercase()) }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = c.surface1,
        border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(c.accentBorder, c.warning.copy(alpha = 0.25f)))),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HudHeaderRow(parachutesCount = sessionState.parachutesCount)
            Spacer(Modifier.height(16.dp))

            HudTimerDisplay(animatedProgress = animatedProgress, formattedTime = formattedTime)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Phone is locked down. Only Essentials & Allowed Apps are accessible.",
                color = c.textMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(16.dp))
            HudAppsBar(
                packedAppInfos = packedAppInfos,
                onLaunchApp = { pkg ->
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                    if (launchIntent != null) context.startActivity(launchIntent)
                },
                onDialClick = { SessionDialerLauncher.launch(context) }
            )
            Spacer(Modifier.height(16.dp))
            HudStrictLockdownBadge()
        }
    }
}

@Composable
private fun HudHeaderRow(parachutesCount: Int) {
    val c = FocusTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(12.dp), color = c.accentSoft, border = BorderStroke(1.dp, c.accentBorder)) {
            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c.accent))
                Spacer(Modifier.width(6.dp))
                Text(text = "DEEP FOCUS ACTIVE", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (parachutesCount > 0) c.warningSoft else c.dangerSoft,
            border = BorderStroke(1.dp, if (parachutesCount > 0) c.warning.copy(alpha = 0.35f) else c.danger.copy(alpha = 0.35f))
        ) {
            Text(
                text = "$parachutesCount Parachutes",
                color = if (parachutesCount > 0) c.warning else c.danger,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun HudTimerDisplay(animatedProgress: Float, formattedTime: String) {
    val c = FocusTheme.colors
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(140.dp)) {
        CircularProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxSize(),
            color = c.accent,
            trackColor = c.accentSoft,
            strokeWidth = 10.dp
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = formattedTime, color = c.textPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(text = "REMAINING", color = c.textMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
        }
    }
}

@Composable
private fun HudAppsBar(
    packedAppInfos: List<AppInfo>,
    onLaunchApp: (String) -> Unit,
    onDialClick: () -> Unit
) {
    val c = FocusTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("ALLOWED APPS & ESSENTIALS", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                painter = painterResource(id = FgIcons.Lock),
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = stringResource(R.string.allowed_apps_locked_session_badge),
                color = c.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onDialClick() }.padding(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = c.accentSoft,
                    border = BorderStroke(1.dp, c.accentBorder),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(painter = painterResource(id = FgIcons.Phone), contentDescription = "Phone Calls", tint = c.accent, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(text = "Calls", color = c.textPrimary, fontSize = 11.sp)
            }
        }

        items(packedAppInfos, key = { it.packageName }) { app ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onLaunchApp(app.packageName) }.padding(4.dp)
            ) {
                AppIconView(packageName = app.packageName, size = 42.dp)
                Spacer(Modifier.height(4.dp))
                Text(text = app.appName.take(7), color = c.textPrimary, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun HudStrictLockdownBadge() {
    val c = FocusTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = c.accentSoft,
        border = BorderStroke(0.8.dp, c.accentBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(painter = painterResource(id = FgIcons.Lock), contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
            Text("Strict Mode Active · Unlocks when timer ends", color = c.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
