package com.focusguard.app.feature.settings.ui.subpages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.BuildConfig
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.settings.domain.FeedbackDraftPolicy

@Composable
fun SendFeedbackScreen(
    onBack: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    val context = LocalContext.current

    val catBug = stringResource(R.string.feedback_cat_bug)
    val catSuggestion = stringResource(R.string.feedback_cat_suggestion)
    val catOther = stringResource(R.string.feedback_cat_other)
    val topics = listOf(catBug, catSuggestion, catOther)

    var selectedTopic by rememberSaveable { mutableStateOf(catBug) }
    var message by rememberSaveable { mutableStateOf("") }
    var includeDeviceInfo by rememberSaveable { mutableStateOf(false) }

    val appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    val androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

    SettingsSubPageScaffold(
        title = stringResource(R.string.feedback_dialog_title),
        subtitle = stringResource(R.string.feedback_dialog_subtitle),
        onBack = onBack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(sp.lg),
            verticalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            Text(
                text = stringResource(R.string.feedback_category_label),
                color = c.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                topics.forEach { topic ->
                    FilterChip(
                        selected = selectedTopic == topic,
                        onClick = { selectedTopic = topic },
                        label = { Text(topic, fontSize = 12.sp) }
                    )
                }
            }

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text(stringResource(R.string.feedback_message_label)) },
                placeholder = { Text(stringResource(R.string.feedback_message_hint)) },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(r.tile),
                color = c.surface1,
                border = BorderStroke(1.dp, c.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(sp.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.feedback_include_device_title),
                            color = c.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.feedback_include_device_subtitle),
                            color = c.textSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Switch(
                        checked = includeDeviceInfo,
                        onCheckedChange = { includeDeviceInfo = it }
                    )
                }
            }

            val subject = FeedbackDraftPolicy.buildSubject(selectedTopic)
            val body = FeedbackDraftPolicy.buildBody(
                userMessage = message,
                includeDeviceInfo = includeDeviceInfo,
                appVersion = appVersion,
                androidVersion = androidVersion,
                deviceModel = deviceModel
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        copyFeedbackDraft(context, subject, body)
                        Toast.makeText(
                            context,
                            context.getString(R.string.feedback_copied_toast),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    shape = RoundedCornerShape(r.tile),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.feedback_copy_draft_cta), fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:${FeedbackDraftPolicy.FEEDBACK_RECIPIENT}")
                            putExtra(Intent.EXTRA_SUBJECT, subject)
                            putExtra(Intent.EXTRA_TEXT, body)
                        }
                        try {
                            context.startActivity(Intent.createChooser(intent, subject))
                        } catch (_: Exception) {
                            copyFeedbackDraft(context, subject, body)
                            Toast.makeText(
                                context,
                                context.getString(R.string.feedback_no_email_app),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.accent,
                        contentColor = c.onAccent
                    ),
                    shape = RoundedCornerShape(r.tile),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = FgIcons.Email),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.feedback_send_email_cta), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun copyFeedbackDraft(context: Context, subject: String, body: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(subject, "$subject\n\n$body"))
}
