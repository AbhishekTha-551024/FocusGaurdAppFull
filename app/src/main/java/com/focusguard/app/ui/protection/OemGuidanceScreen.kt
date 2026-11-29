package com.focusguard.app.ui.protection
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme

import android.content.Context
import android.os.PowerManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.ui.protection.components.OemGuidanceAutostartCard
import com.focusguard.app.ui.protection.components.OemGuidanceRecentAppsCard
import com.focusguard.app.ui.theme.FocusGuardTheme
import com.focusguard.app.utils.OemCompatibility

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OemGuidanceScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val oemProfile = remember { OemCompatibility.getGuidanceProfile(context) }

    var isBatteryOptimizationIgnored by remember {
        mutableStateOf(OemCompatibility.isBatteryOptimizationIgnored(context))
    }
    var isAutoRevokeWhitelisted by remember {
        mutableStateOf(OemCompatibility.isAutoRevokeWhitelisted(context))
    }

    FocusGuardTheme {
        val c = FocusTheme.colors
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Background Protection Guide",
                            color = c.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                painter = painterResource(id = FgIcons.ArrowBack),
                                contentDescription = "Back",
                                tint = c.textPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background)
                )
            },
            containerColor = c.background
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(c.background)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Header Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = c.surface1),
                        border = BorderStroke(1.dp, c.warning.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(c.warningSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = FgIcons.BatteryCharging),
                                    contentDescription = null,
                                    tint = c.warning,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Unrestricted Battery Usage",
                                    color = c.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Allow FocusGuard to run in the background without battery restrictions so protection stays active.",
                                    color = c.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }

                    // Step 1: Battery Optimization (Standard API)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = c.surface1),
                        border = BorderStroke(
                            1.dp,
                            if (isBatteryOptimizationIgnored) c.success.copy(alpha = 0.4f) else c.accent.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(if (isBatteryOptimizationIgnored) c.successSoft else c.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = if (isBatteryOptimizationIgnored) FgIcons.Check else FgIcons.Power),
                                        contentDescription = null,
                                        tint = if (isBatteryOptimizationIgnored) c.success else c.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = "Step 1: Disable Battery Optimization",
                                    color = c.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Allow FocusGuard to run unrestricted in the background so it never gets paused by Android.",
                                color = c.textSecondary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                            Button(
                                onClick = {
                                    OemCompatibility.requestBatteryOptimizationExemption(context)
                                    isBatteryOptimizationIgnored = OemCompatibility.isBatteryOptimizationIgnored(context)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isBatteryOptimizationIgnored) c.successSoft else c.accent,
                                    contentColor = if (isBatteryOptimizationIgnored) c.success else c.onAccent
                                )
                            ) {
                                Text(
                                    text = if (isBatteryOptimizationIgnored) "Unrestricted Battery Active ✓" else "Allow Unrestricted Battery",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Step 2: OEM Specific Autostart or App Battery Settings
                    OemGuidanceAutostartCard(context = context, profile = oemProfile)

                    // Step 3: Recent Apps Lock Guidance & Heartbeat
                    OemGuidanceRecentAppsCard()

                    // Step 4: Android Auto-Revoke / Hibernation Exemption (H4)
                    Card(
                        shape = RoundedCornerShape(FocusTheme.radii.card),
                        colors = CardDefaults.cardColors(containerColor = c.surface1),
                        border = BorderStroke(
                            1.dp,
                            if (isAutoRevokeWhitelisted) c.success.copy(alpha = 0.4f) else c.warning.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(FocusTheme.spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(FocusTheme.spacing.md)
                        ) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.focusguard.app.R.string.oem_autorevoke_title),
                                color = c.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.focusguard.app.R.string.oem_autorevoke_desc),
                                color = c.textSecondary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                            Button(
                                onClick = {
                                    OemCompatibility.openAppDetailsForAutoRevoke(context)
                                    isAutoRevokeWhitelisted = OemCompatibility.isAutoRevokeWhitelisted(context)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(FocusTheme.radii.tile),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAutoRevokeWhitelisted) c.successSoft else c.accent,
                                    contentColor = if (isAutoRevokeWhitelisted) c.success else c.onAccent
                                )
                            ) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(
                                        if (isAutoRevokeWhitelisted) com.focusguard.app.R.string.oem_autorevoke_ok
                                        else com.focusguard.app.R.string.oem_autorevoke_cta
                                    ),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
