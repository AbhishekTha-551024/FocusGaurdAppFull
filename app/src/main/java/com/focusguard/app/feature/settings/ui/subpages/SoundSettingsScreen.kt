package com.focusguard.app.feature.settings.ui.subpages

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.settings.ui.components.SettingsGroupCard
import com.focusguard.app.feature.settings.ui.components.SettingsGroupDivider
import com.focusguard.app.feature.settings.ui.components.SettingsSectionHeader
import com.focusguard.app.feature.settings.ui.components.SettingsToggleRow

@Composable
fun SoundSettingsScreen(
    soundsEnabled: Boolean,
    hapticsEnabled: Boolean,
    onToggleSounds: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalFocusFeedback.current

    val ringerMode = remember(context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
    }
    val isSilentOrVibrate = ringerMode != AudioManager.RINGER_MODE_NORMAL

    SettingsSubPageScaffold(
        title = stringResource(R.string.settings_sound_page_title),
        subtitle = stringResource(R.string.settings_sound_page_subtitle),
        onBack = onBack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(sp.lg),
            verticalArrangement = Arrangement.spacedBy(sp.lg)
        ) {
            if (isSilentOrVibrate) {
                Surface(
                    shape = RoundedCornerShape(r.tile),
                    color = c.warningSoft,
                    border = BorderStroke(1.dp, c.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(sp.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = FgIcons.SoundWave),
                            contentDescription = null,
                            tint = c.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_sound_silent_notice),
                            color = c.textPrimary,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsSectionHeader(title = stringResource(R.string.settings_section_experience))
                SettingsGroupCard {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_row_sounds_title),
                        subtitle = stringResource(R.string.settings_row_sounds_subtitle),
                        leadingIcon = FgIcons.SoundWave,
                        leadingTint = c.success,
                        leadingBg = c.successSoft,
                        checked = soundsEnabled,
                        onCheckedChange = onToggleSounds
                    )
                    SettingsGroupDivider()
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_row_haptics_title),
                        subtitle = stringResource(R.string.settings_row_haptics_subtitle),
                        leadingIcon = FgIcons.Vibration,
                        leadingTint = c.accent,
                        leadingBg = c.accentSoft,
                        checked = hapticsEnabled,
                        onCheckedChange = onToggleHaptics
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsSectionHeader(title = stringResource(R.string.settings_sound_test_section))
                Surface(
                    shape = RoundedCornerShape(r.card),
                    color = c.surface1,
                    border = BorderStroke(1.dp, c.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(sp.md),
                        verticalArrangement = Arrangement.spacedBy(sp.md)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_sound_test_desc),
                            color = c.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(sp.sm)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    feedback?.onDialDetent(isMajor = true, view = view)
                                },
                                shape = RoundedCornerShape(r.tile),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_sound_test_tick),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Button(
                                onClick = {
                                    feedback?.onLockConfirm(view = view)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.accent,
                                    contentColor = c.onAccent
                                ),
                                shape = RoundedCornerShape(r.tile),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = FgIcons.SoundWave),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.settings_sound_test_confirm),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
