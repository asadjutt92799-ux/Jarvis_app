package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AssistantLanguage
import com.example.ui.theme.ArcBlue
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepReactorBlue
import com.example.ui.theme.HudOutlineActive
import com.example.ui.theme.HudOutlineSubtle
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceGlass
import com.example.ui.theme.IceCore
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UrduFontFamily

@Composable
fun CommandDock(
    draftInput: String,
    language: AssistantLanguage,
    isListening: Boolean,
    isProcessingSpeech: Boolean,
    isGenerating: Boolean,
    partialTranscript: String,
    lastTranscript: String,
    rmsLevel: Float,
    onDraftChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onMicClick: () -> Unit,
    onSystemVoiceClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val isUrdu = language == AssistantLanguage.URDU

    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(820),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mic_ring",
    )

    val micFill by animateColorAsState(
        targetValue = if (isListening) ArcCyan else DeepReactorBlue,
        label = "mic_fill",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianDeep.copy(alpha = 0.0f),
                        ObsidianDeep.copy(alpha = 0.90f),
                        ObsidianDeep,
                    )
                )
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Live SpeechRecognizer partial / transcribing transcript indicator
        val showTranscriptBar = isListening || isProcessingSpeech
        val displayTranscript = when {
            partialTranscript.isNotBlank() -> partialTranscript
            isProcessingSpeech && lastTranscript.isNotBlank() -> lastTranscript
            isProcessingSpeech -> if (isUrdu) "آپ کی آواز تبدیل کی جا رہی ہے..." else "Converting speech to text..."
            else -> if (isUrdu) "بولیں حضور، میں سن رہا ہوں..." else "Speak now, sir. I am listening..."
        }
        AnimatedVisibility(visible = showTranscriptBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(HudSurface.copy(alpha = 0.94f))
                    .border(1.dp, HudOutlineActive, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .scale(if (isListening) 1f + rmsLevel * 0.45f else 1f)
                        .clip(CircleShape)
                        .background(ArcCyan),
                )
                Text(
                    text = displayTranscript,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = IceCore,
                        fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                    ),
                    maxLines = 3,
                    modifier = Modifier.testTag("live_speech_transcript"),
                )
            }
        }

        // Main command input + Send + prominent Arc Mic button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                OutlinedTextField(
                    value = draftInput,
                    onValueChange = onDraftChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("message_input_field"),
                    placeholder = {
                        Text(
                            text = stringResource(
                                if (isUrdu) R.string.hint_input_ur else R.string.hint_input_en
                            ),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextSecondary,
                                fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                                fontSize = if (isUrdu) 15.sp else 14.sp,
                            ),
                            maxLines = 1,
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = TextPrimary,
                        fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodyLarge.fontFamily,
                        fontSize = if (isUrdu) 16.sp else 15.sp,
                    ),
                    maxLines = 3,
                    singleLine = false,
                    shape = RoundedCornerShape(26.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draftInput.isNotBlank() && !isGenerating) {
                                onSendClick()
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = HudSurfaceGlass,
                        unfocusedContainerColor = HudSurfaceGlass,
                        focusedBorderColor = ArcCyan,
                        unfocusedBorderColor = HudOutlineSubtle,
                        cursorColor = ArcCyan,
                    ),
                    trailingIcon = {
                        if (draftInput.isNotBlank() && !isGenerating) {
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSendClick()
                                },
                                modifier = Modifier.testTag("send_message_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.cd_send_message),
                                    tint = ArcCyan,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        } else if (!isListening && !isGenerating) {
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSystemVoiceClick()
                                },
                                modifier = Modifier.testTag("voice_popup_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RecordVoiceOver,
                                    contentDescription = stringResource(R.string.cd_voice_popup),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    },
                )
            }

            // Prominent Arc Microphone Button (60.dp touch target)
            Box(contentAlignment = Alignment.Center) {
                if (isListening) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .scale((pulseScale + rmsLevel * 0.18f).coerceAtMost(1.38f))
                            .clip(CircleShape)
                            .border(2.dp, ArcCyan.copy(alpha = 0.55f), CircleShape),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = if (isListening) {
                                    listOf(IceCore, ArcCyan, DeepReactorBlue)
                                } else {
                                    listOf(ArcBlue, micFill, ObsidianDeep)
                                }
                            )
                        )
                        .border(
                            width = if (isListening) 2.dp else 1.5.dp,
                            color = if (isListening) IceCore else ArcCyan.copy(alpha = 0.8f),
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = Color.White),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMicClick()
                            },
                        )
                        .testTag("microphone_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = stringResource(
                            if (isListening) R.string.cd_mic_stop else R.string.cd_mic_start
                        ),
                        tint = if (isListening) ObsidianDeep else IceCore,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}
