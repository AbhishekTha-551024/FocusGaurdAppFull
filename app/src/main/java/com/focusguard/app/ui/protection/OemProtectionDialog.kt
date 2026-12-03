package com.focusguard.app.ui.protection
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.focusguard.app.ui.protection.components.OemAutostartCard
import com.focusguard.app.ui.protection.components.OemBatteryOptimizationCard
import com.focusguard.app.ui.protection.components.OemRecentAppsLockCard
import com.focusguard.app.ui.theme.*
import com.focusguard.app.utils.OemCompatibility

@Composable
fun OemProtectionDialog(
    onDismiss: () -> Unit,
    onAcknowledge: () -> Unit = onDismiss
) {
    val context = LocalContext.current
    val profile = remember { OemCompatibility.getGuidanceProfile(context) }

    val c = FocusTheme.colors
    var isBatteryIgnored by remember {
        mutableStateOf(OemCompatibility.isBatteryOptimizationIgnored(context))
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isBatteryIgnored = OemCompatibility.isBatteryOptimizationIgnored(context)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(26.dp)),
            color = c.surface1,
            border = BorderStroke(1.5.dp, c.warning.copy(alpha = 0.6f)),
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.surface1)
            ) {
                // ── HEADER ────────────────────────────────────────────────────────
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Brand Icon Badge
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(c.warningSoft)
                                .border(1.dp, c.warning.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = FgIcons.BatteryCharging),
                                contentDescription = null,
                                tint = c.warning,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        // Permission Badge
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.warningSoft,
                            border = BorderStroke(1.dp, c.warning.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = "BACKGROUND BATTERY PERMISSION",
                                color = c.warning,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        // Dynamic Headline
                        Text(
                            text = profile.dialogHeadline,
                            color = c.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            lineHeight = 24.sp
                        )
                    }

                    // Close icon top-right
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = FgIcons.Close),
                            contentDescription = "Close",
                            tint = c.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = c.borderSubtle, thickness = 1.dp)

                // ── SCROLLABLE BODY ────────────────────────────────────────────────
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Kyun Zaroori Hai Banner
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.surface2,
                        border = BorderStroke(1.dp, c.warning.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = FgIcons.Info),
                                contentDescription = null,
                                tint = c.warning,
                                modifier = Modifier
                                    .size(20.dp)
                                    .padding(top = 2.dp)
                            )
                            Column {
                                Text(
                                    text = "Why Is This Needed?",
                                    color = c.warning,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = profile.whyNeeded,
                                    color = c.textPrimary,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }

                    // ── STEP 1: Battery Optimization Exemption ──────────────────────
                    OemBatteryOptimizationCard(
                        context = context,
                        profile = profile,
                        isBatteryIgnored = isBatteryIgnored,
                        onBatteryStatusChanged = { isBatteryIgnored = it }
                    )

                    // ── STEP 2: OEM Auto-Start & Background Launch ──────────────────
                    OemAutostartCard(
                        context = context,
                        profile = profile
                    )

                    // ── STEP 3: Recent Apps Lock (Collapsible) ─────────────────────
                    OemRecentAppsLockCard()
                }

                // ── FOOTER ACTIONS ─────────────────────────────────────────────────
                HorizontalDivider(color = c.borderSubtle, thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, c.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.textSecondary)
                    ) {
                        Text("Later", fontSize = 13.sp)
                    }

                    Button(
                        onClick = {
                            onAcknowledge()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(2f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.success,
                            contentColor = c.onSuccess
                        )
                    ) {
                        Icon(
                            painter = painterResource(id = FgIcons.Shield),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "I've Allowed Auto-Start ✓",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
