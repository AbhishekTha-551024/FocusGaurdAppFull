package com.focusguard.app.feature.home.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.datastore.TamperAlertState
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.policy.TamperEvidenceReason

@Composable
fun TamperAlertCard(
    alert: TamperAlertState?,
    onDismiss: () -> Unit
) {
    if (alert == null || alert.reason == TamperEvidenceReason.NONE) return
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing

    val (titleRes, bodyRes) = when (alert.reason) {
        TamperEvidenceReason.SKIPPED_BOOT_DETECTED ->
            R.string.tamper_alert_skipped_boot_title to R.string.tamper_alert_skipped_boot_body
        TamperEvidenceReason.SERVICE_UNBOUND_AFTER_BOOT ->
            R.string.tamper_alert_unbound_title to R.string.tamper_alert_unbound_body
        TamperEvidenceReason.SERVICE_BOUND_BUT_INERT ->
            R.string.tamper_alert_inert_title to R.string.tamper_alert_inert_body
        TamperEvidenceReason.NONE -> return
    }

    Card(
        shape = RoundedCornerShape(r.card),
        colors = CardDefaults.cardColors(containerColor = c.dangerSoft),
        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.xxs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(sp.sm)
            ) {
                Icon(
                    painter = painterResource(id = FgIcons.Shield),
                    contentDescription = null,
                    tint = c.danger,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(titleRes),
                    color = c.danger,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.common_dismiss),
                        color = c.textPrimary,
                        fontSize = 12.sp
                    )
                }
            }
            Text(
                text = stringResource(bodyRes),
                color = c.textPrimary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
        }
    }
}
