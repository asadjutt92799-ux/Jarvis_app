package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AssistantLanguage
import com.example.model.ReactorState
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.HudOutlineSubtle
import com.example.ui.theme.HudSurface
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UrduFontFamily

@Composable
fun HudTopBar(
    language: AssistantLanguage,
    reactorState: ReactorState,
    autoSpeak: Boolean,
    onLanguageSelected: (AssistantLanguage) -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dotColor by animateColorAsState(
        targetValue = when (reactorState) {
            ReactorState.LISTENING -> ArcCyan
            ReactorState.THINKING -> Color(0xFF7DD3FC)
            ReactorState.SPEAKING -> SuccessEmerald
            ReactorState.ERROR -> AlertAmber
            ReactorState.IDLE -> ArcCyan.copy(alpha = 0.8f)
        },
        label = "status_dot",
    )

    val statusText = when (reactorState) {
        ReactorState.IDLE -> stringResource(
            if (language == AssistantLanguage.URDU) R.string.status_ready_ur else R.string.status_ready_en
        )
        ReactorState.LISTENING -> stringResource(
            if (language == AssistantLanguage.URDU) R.string.status_listening_ur else R.string.status_listening_en
        )
        ReactorState.THINKING -> stringResource(
            if (language == AssistantLanguage.URDU) R.string.status_thinking_ur else R.string.status_thinking_en
        )
        ReactorState.SPEAKING -> stringResource(
            if (language == AssistantLanguage.URDU) R.string.status_speaking_ur else R.string.status_speaking_en
        )
        ReactorState.ERROR -> stringResource(
            if (language == AssistantLanguage.URDU) R.string.status_error_ur else R.string.status_error_en
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Brand Wordmark + Live Status
        Column(modifier = Modifier.padding(start = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = stringResource(R.string.brand_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = dotColor,
                    fontFamily = if (language == AssistantLanguage.URDU) UrduFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                    letterSpacing = if (language == AssistantLanguage.URDU) 0.sp else 1.2.sp,
                ),
                modifier = Modifier.padding(start = 16.dp),
            )
        }

        // Right Controls: Language Pill + Auto-Speak + History + Settings
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanguageSwitchPill(
                selected = language,
                onSelect = onLanguageSelected,
            )

            IconButton(
                onClick = onToggleAutoSpeak,
                modifier = Modifier.testTag("toggle_auto_speak_button"),
            ) {
                Icon(
                    imageVector = if (autoSpeak) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                    contentDescription = stringResource(R.string.cd_tts_toggle),
                    tint = if (autoSpeak) ArcCyan else TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }

            IconButton(
                onClick = onOpenHistory,
                modifier = Modifier.testTag("open_history_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = stringResource(R.string.cd_history),
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("open_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = TextPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun LanguageSwitchPill(
    selected: AssistantLanguage,
    onSelect: (AssistantLanguage) -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(end = 2.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(HudSurface.copy(alpha = 0.85f))
            .border(1.dp, HudOutlineSubtle, RoundedCornerShape(24.dp))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssistantLanguage.entries.forEach { lang ->
            val active = lang == selected
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (active) ArcCyan else Color.Transparent)
                    .clickable { onSelect(lang) }
                    .testTag("lang_chip_${lang.code}")
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = lang.displayLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = if (lang == AssistantLanguage.URDU) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = if (lang == AssistantLanguage.URDU) 12.sp else 11.sp,
                        letterSpacing = 0.sp,
                    ),
                    color = if (active) ObsidianDeep else TextSecondary,
                )
            }
        }
    }
}
