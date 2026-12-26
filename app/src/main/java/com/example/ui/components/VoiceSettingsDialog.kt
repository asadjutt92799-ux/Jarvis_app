package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AssistantLanguage
import com.example.model.TtsStatus
import com.example.model.VoiceSettings
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.HudOutlineSubtle
import com.example.ui.theme.HudSurface
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UrduFontFamily
import java.util.Locale

@Composable
fun VoiceSettingsDialog(
    language: AssistantLanguage,
    settings: VoiceSettings,
    ttsStatus: TtsStatus,
    isLiveAiConnected: Boolean,
    onToggleAutoSpeak: () -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isUrdu = language == AssistantLanguage.URDU

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudSurface,
        titleContentColor = TextPrimary,
        title = {
            Text(
                text = stringResource(if (isUrdu) R.string.settings_title_ur else R.string.settings_title_en),
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextPrimary,
                    fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.headlineSmall.fontFamily,
                    letterSpacing = if (isUrdu) 0.sp else 1.2.sp,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Auto-speak toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(if (isUrdu) R.string.auto_speak_ur else R.string.auto_speak_en),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = TextPrimary,
                            fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodyLarge.fontFamily,
                        ),
                    )
                    Switch(
                        checked = settings.autoSpeak,
                        onCheckedChange = { onToggleAutoSpeak() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianDeep,
                            checkedTrackColor = ArcCyan,
                        ),
                        modifier = Modifier.testTag("settings_auto_speak_switch"),
                    )
                }

                // Speech rate slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(if (isUrdu) R.string.voice_rate_ur else R.string.voice_rate_en),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                            ),
                        )
                        Text(
                            text = String.format(Locale.US, "%.2fx", settings.speechRate),
                            style = MaterialTheme.typography.labelSmall.copy(color = ArcCyan),
                        )
                    }
                    Slider(
                        value = settings.speechRate,
                        onValueChange = onSpeechRateChange,
                        valueRange = 0.65f..1.30f,
                        colors = SliderDefaults.colors(
                            thumbColor = ArcCyan,
                            activeTrackColor = ArcCyan,
                            inactiveTrackColor = HudOutlineSubtle,
                        ),
                    )
                }

                // Pitch slider (lower = deeper male tone)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(if (isUrdu) R.string.voice_pitch_ur else R.string.voice_pitch_en),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                            ),
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f", settings.pitch),
                            style = MaterialTheme.typography.labelSmall.copy(color = ArcCyan),
                        )
                    }
                    Slider(
                        value = settings.pitch,
                        onValueChange = onPitchChange,
                        valueRange = 0.65f..1.15f,
                        colors = SliderDefaults.colors(
                            thumbColor = ArcCyan,
                            activeTrackColor = ArcCyan,
                            inactiveTrackColor = HudOutlineSubtle,
                        ),
                    )
                }

                // Test voice + reset
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onTestVoice,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_voice_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = ArcCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = if (isUrdu) "ٹیسٹ آواز" else "Test Voice",
                            color = ArcCyan,
                            maxLines = 1,
                        )
                    }
                    TextButton(
                        onClick = onResetDefaults,
                        modifier = Modifier.testTag("reset_voice_button"),
                    ) {
                        Text(
                            text = stringResource(if (isUrdu) R.string.reset_defaults_ur else R.string.reset_defaults_en),
                            color = TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }

                // Honest TTS Voice Availability Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianDeep.copy(alpha = 0.65f))
                        .border(1.dp, HudOutlineSubtle, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(if (isUrdu) R.string.voice_status_ur else R.string.voice_status_en),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = ArcCyan,
                            fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                        ),
                    )
                    StatusRow(
                        label = "English TTS",
                        ok = ttsStatus.englishAvailable,
                    )
                    StatusRow(
                        label = "Urdu TTS (ur-PK)",
                        ok = ttsStatus.urduAvailable,
                        missingNote = "Install Urdu voice in device TTS settings if silent",
                    )
                    if (ttsStatus.activeVoiceName.isNotBlank()) {
                        Text(
                            text = "Voice: ${ttsStatus.activeVoiceName}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                        )
                    }
                }

                // AI Brain / Firebase AI Logic live status card
                val statusAccent = if (isLiveAiConnected) SuccessEmerald else AlertAmber
                val statusContainer = if (isLiveAiConnected) ObsidianDeep.copy(alpha = 0.72f) else AlertAmberContainer.copy(alpha = 0.75f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusContainer)
                        .border(1.dp, statusAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isLiveAiConnected) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(if (isUrdu) R.string.ai_status_title_ur else R.string.ai_status_title_en),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = statusAccent,
                                fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(if (isUrdu) R.string.ai_status_body_ur else R.string.ai_status_body_en),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextPrimary,
                            fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                            lineHeight = if (isUrdu) 22.sp else 17.sp,
                        ),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArcCyan,
                    contentColor = ObsidianDeep,
                ),
                modifier = Modifier.testTag("settings_done_button"),
            ) {
                Text(
                    text = stringResource(if (isUrdu) R.string.done_ur else R.string.done_en),
                )
            }
        },
    )
}

@Composable
private fun StatusRow(
    label: String,
    ok: Boolean,
    missingNote: String? = null,
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                contentDescription = null,
                tint = if (ok) SuccessEmerald else AlertAmber,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = if (ok) "$label · Ready" else "$label · Unavailable",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (ok) TextPrimary else AlertAmber,
                ),
            )
        }
        if (!ok && missingNote != null) {
            Text(
                text = missingNote,
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                modifier = Modifier.padding(start = 21.dp),
            )
        }
    }
}
