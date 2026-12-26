package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AssistantLanguage
import com.example.model.ChatMessage
import com.example.model.JarvisPersona
import com.example.model.MessageSender
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.ArcBlue
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.AssistantBubbleBorder
import com.example.ui.theme.AssistantBubbleFill
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.UrduFontFamily
import com.example.ui.theme.UserBubbleBorder
import com.example.ui.theme.UserBubbleFill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MessageBubble(
    message: ChatMessage,
    isSpeakingThis: Boolean,
    isStreaming: Boolean = false,
    onSpeakClick: () -> Unit,
    onCopyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUser = message.sender == MessageSender.USER
    val isUrduText = message.language == AssistantLanguage.URDU || JarvisPersona.containsUrduScript(message.content)

    val bubbleShape = if (isUser) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }

    val fillColor = if (isUser) UserBubbleFill else AssistantBubbleFill
    val borderColor = if (isUser) UserBubbleBorder.copy(alpha = 0.45f) else AssistantBubbleBorder.copy(alpha = if (isSpeakingThis) 0.9f else 0.4f)
    val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(bubbleShape)
                .background(fillColor.copy(alpha = if (isUser) 0.9f else 0.92f))
                .border(1.dp, borderColor, bubbleShape)
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
        ) {
            Column {
                // Header row: role + language tag + optional SAMPLE badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (isUser) {
                            if (isUrduText) "آپ" else "YOU"
                        } else {
                            "JARVIS"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isUser) ArcBlue else ArcCyan,
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (isUser && isUrduText) UrduFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                            letterSpacing = if (isUser && isUrduText) 0.sp else 1.2.sp,
                        ),
                    )
                    if (message.isSample && !isUser) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(AlertAmberContainer)
                                .border(0.5.dp, AlertAmber.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    if (isUrduText) R.string.sample_badge_ur else R.string.sample_badge_en
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = AlertAmber,
                                    fontSize = 9.sp,
                                    fontFamily = if (isUrduText) UrduFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                                ),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextTertiary,
                            fontSize = 9.sp,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Message text with automatic RTL for Urdu script
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isUrduText) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = TextPrimary,
                            fontFamily = if (isUrduText) UrduFontFamily else MaterialTheme.typography.bodyLarge.fontFamily,
                            fontSize = if (isUrduText) 16.sp else 15.sp,
                            lineHeight = if (isUrduText) 28.sp else 23.sp,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 4.dp),
                    )
                }

                if (!isUser && !isStreaming) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onCopyClick,
                            modifier = Modifier.testTag("copy_message_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_message),
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        IconButton(
                            onClick = onSpeakClick,
                            modifier = Modifier.testTag("speak_message_button"),
                        ) {
                            Icon(
                                imageVector = if (isSpeakingThis) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = stringResource(
                                    if (isSpeakingThis) R.string.cd_stop_speaking else R.string.cd_speak_message
                                ),
                                tint = if (isSpeakingThis) ArcCyan else TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}
