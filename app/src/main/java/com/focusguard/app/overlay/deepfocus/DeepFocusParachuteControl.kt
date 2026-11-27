package com.focusguard.app.overlay.deepfocus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Deliberate two-step Emergency Exit (Parachute) control rendered on the Deep Focus screen.
 * Requires explicit confirmation so the user cannot accidentally break a focus lockdown session.
 */
@Composable
fun DeepFocusParachuteControl(
    parachutesCount: Int,
    onEmergencyAbort: () -> Unit,
    modifier: Modifier = Modifier
) {
    var awaitingConfirmation by remember { mutableStateOf(false) }

    LaunchedEffect(parachutesCount) {
        if (parachutesCount <= 0) awaitingConfirmation = false
    }

    if (parachutesCount <= 0) {
        Text(
            text = "0 Emergency Parachutes Left Today",
            color = Color(0x88F87171),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = modifier.padding(top = 6.dp)
        )
        return
    }

    if (!awaitingConfirmation) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0x18EF4444),
            border = BorderStroke(1.dp, Color(0x55EF4444)),
            modifier = modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable { awaitingConfirmation = true }
        ) {
            Text(
                text = "Emergency Exit · $parachutesCount parachute left",
                color = Color(0xFFFCA5A5),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
            )
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "End lockdown now? Consumes 1 parachute.",
                color = Color(0xFFFCA5A5),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0x1AFFFFFF),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { awaitingConfirmation = false }
                ) {
                    Text(
                        text = "Stay Locked",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0x33EF4444),
                    border = BorderStroke(1.5.dp, Color(0xFFEF4444)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            awaitingConfirmation = false
                            onEmergencyAbort()
                        }
                ) {
                    Text(
                        text = "Confirm Exit",
                        color = Color(0xFFFECACA),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
