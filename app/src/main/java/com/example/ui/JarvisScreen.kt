package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AssistantLanguage
import com.example.model.ChatMessage
import com.example.model.JarvisPersona
import com.example.model.MessageSender
import com.example.model.ReactorState
import com.example.ui.components.ArcReactorCore
import com.example.ui.components.CommandDock
import com.example.ui.components.HistorySheet
import com.example.ui.components.HudTopBar
import com.example.ui.components.MessageBubble
import com.example.ui.components.VoiceSettingsDialog
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepReactorBlue
import com.example.ui.theme.HudNavy
import com.example.ui.theme.HudOutlineSubtle
import com.example.ui.theme.HudSurface
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UrduFontFamily
import kotlinx.coroutines.launch

@Composable
fun JarvisScreen(
    viewModel: JarvisViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val copyMsgEn = stringResource(R.string.copy_success_en)
    val copyMsgUr = stringResource(R.string.copy_success_ur)

    val systemVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
            val recognized = matches.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
            if (recognized.isNotEmpty()) {
                viewModel.onSystemVoiceResult(recognized)
            } else {
                viewModel.onSystemVoiceError(
                    if (uiState.language == AssistantLanguage.URDU) {
                        "کوئی لفظ واضح نہیں سنا گیا۔ دوبارہ کوشش کریں۔"
                    } else {
                        "No words were recognized. Please try again."
                    }
                )
            }
        }
    }

    val launchSystemVoicePopup: () -> Unit = {
        try {
            if (viewModel.isSystemVoiceAvailable()) {
                systemVoiceLauncher.launch(viewModel.buildSystemVoiceIntent())
            } else {
                viewModel.onSystemVoiceError(
                    if (uiState.language == AssistantLanguage.URDU) {
                        "اس ڈیوائس پر گوگل وائس ان پٹ دستیاب نہیں ہے۔ براہ کرم نیچے ٹائپ کریں۔"
                    } else {
                        "No speech recognition app is installed on this device. You can type below."
                    }
                )
            }
        } catch (e: Exception) {
            viewModel.onSystemVoiceError(
                e.localizedMessage ?: "Unable to launch voice input dialog."
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.startVoiceListening()
        } else {
            val activity = context.findActivity()
            val permanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.RECORD_AUDIO,
                )
            viewModel.onMicPermissionDenied(permanentlyDenied = permanentlyDenied)
        }
    }

    val handleMicClick: () -> Unit = {
        if (uiState.voiceInput.isListening) {
            viewModel.stopVoiceListening()
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                viewModel.startVoiceListening()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val handleSystemVoiceClick: () -> Unit = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            launchSystemVoicePopup()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val hasMessages = uiState.messages.isNotEmpty() || !uiState.streamingAssistantText.isNullOrEmpty()
    val totalItemCount = uiState.messages.size + if (!uiState.streamingAssistantText.isNullOrEmpty()) 1 else 0

    LaunchedEffect(totalItemCount, uiState.streamingAssistantText?.length) {
        if (totalItemCount > 0) {
            listState.animateScrollToItem(totalItemCount - 1)
        }
    }

    val isUrdu = uiState.language == AssistantLanguage.URDU

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDeep),
    ) {
        // Futuristic atmospheric HUD background with subtle grid & radial glow
        HudBackgroundBackdrop(modifier = Modifier.fillMaxSize())

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .imePadding(),
                ) {
                    // Top HUD bar
                    HudTopBar(
                        language = uiState.language,
                        reactorState = uiState.reactorState,
                        autoSpeak = uiState.voiceSettings.autoSpeak,
                        onLanguageSelected = viewModel::setLanguage,
                        onToggleAutoSpeak = viewModel::toggleAutoSpeak,
                        onOpenHistory = viewModel::openHistorySheet,
                        onOpenSettings = viewModel::openSettingsDialog,
                    )

                    // Honest Sample Mode Notice Strip (shown whenever Firebase AI Logic is inactive)
                    if (!uiState.isLiveAiConnected) {
                        SampleModeNoticeStrip(
                            language = uiState.language,
                            onClick = viewModel::openSettingsDialog,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                        )
                    }

                    // Transient error / permission banner with optional Voice Popup or App Settings actions
                    val bannerMessage = uiState.voiceInput.errorMessage ?: uiState.transientBanner
                    AnimatedVisibility(visible = !bannerMessage.isNullOrBlank()) {
                        if (!bannerMessage.isNullOrBlank()) {
                            AlertNoticeBanner(
                                message = bannerMessage,
                                isUrdu = isUrdu || JarvisPersona.containsUrduScript(bannerMessage),
                                showVoicePopupAction = uiState.voiceInput.suggestSystemVoiceFallback && !uiState.showOpenAppSettingsAction,
                                showSettingsAction = uiState.showOpenAppSettingsAction,
                                onVoicePopupClick = launchSystemVoicePopup,
                                onOpenSettingsClick = { openAppSettings(context) },
                                onDismiss = viewModel::clearBanner,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }

                    // Center Stage: Hero Arc Reactor when empty, compact reactor header when conversing
                    AnimatedContent(
                        targetState = hasMessages,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        label = "stage_transition",
                    ) { showingChat ->
                        if (!showingChat) {
                            EmptyReactorHero(
                                language = uiState.language,
                                reactorState = uiState.reactorState,
                                rmsLevel = uiState.voiceInput.rmsLevel,
                                onReactorTap = handleMicClick,
                                onStarterTap = { prompt -> viewModel.sendMessage(prompt) },
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Compact interactive reactor strip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    ArcReactorCore(
                                        state = uiState.reactorState,
                                        rmsLevel = uiState.voiceInput.rmsLevel,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clickable { handleMicClick() },
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when (uiState.reactorState) {
                                                ReactorState.LISTENING -> if (isUrdu) "میں سن رہا ہوں حضور..." else "Listening to voice input..."
                                                ReactorState.THINKING -> if (isUrdu) "جواب تیار کیا جا رہا ہے..." else "Composing response..."
                                                ReactorState.SPEAKING -> if (isUrdu) "جاروس بول رہا ہے..." else "Speaking aloud..."
                                                else -> if (isUrdu) "بات چیت فعال ہے" else "Active conversation"
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = TextSecondary,
                                                fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (uiState.isSpeaking) {
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(HudSurface)
                                                .border(1.dp, ArcCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                                .clickable { viewModel.stopSpeaking() }
                                                .testTag("stop_tts_chip")
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = if (isUrdu) "روکیں" else "STOP",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = ArcCyan,
                                                    fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                                                ),
                                            )
                                        }
                                    }
                                }

                                // Conversation list
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(
                                        items = uiState.messages,
                                        key = { it.id },
                                    ) { message ->
                                        MessageBubble(
                                            message = message,
                                            isSpeakingThis = uiState.isSpeaking && uiState.speakingMessageId == message.id,
                                            onSpeakClick = { viewModel.speakMessage(message) },
                                            onCopyClick = {
                                                copyToClipboard(context, message.content)
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        if (isUrdu) copyMsgUr else copyMsgEn
                                                    )
                                                }
                                            },
                                        )
                                    }

                                    val streaming = uiState.streamingAssistantText
                                    if (!streaming.isNullOrEmpty()) {
                                        item(key = "streaming_bubble") {
                                            MessageBubble(
                                                message = ChatMessage(
                                                    id = -1L,
                                                    sessionId = uiState.activeSessionId ?: -1L,
                                                    sender = MessageSender.ASSISTANT,
                                                    content = streaming,
                                                    language = uiState.language,
                                                    isSample = !uiState.isLiveAiConnected,
                                                ),
                                                isSpeakingThis = false,
                                                isStreaming = true,
                                                onSpeakClick = {},
                                                onCopyClick = {},
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Command Dock with Arc Microphone button
                    CommandDock(
                        draftInput = uiState.draftInput,
                        language = uiState.language,
                        isListening = uiState.voiceInput.isListening,
                        isProcessingSpeech = uiState.voiceInput.isProcessing,
                        isGenerating = uiState.isGenerating,
                        partialTranscript = uiState.voiceInput.partialTranscript,
                        lastTranscript = uiState.voiceInput.lastTranscript,
                        rmsLevel = uiState.voiceInput.rmsLevel,
                        onDraftChange = viewModel::updateDraftInput,
                        onSendClick = { viewModel.sendMessage() },
                        onMicClick = handleMicClick,
                        onSystemVoiceClick = handleSystemVoiceClick,
                        modifier = Modifier.navigationBarsPadding(),
                    )
                }
            }
        }
    }

    if (uiState.showHistorySheet) {
        HistorySheet(
            sessions = uiState.sessions,
            activeSessionId = uiState.activeSessionId,
            language = uiState.language,
            onDismiss = viewModel::closeHistorySheet,
            onSelectSession = viewModel::selectSession,
            onNewSession = viewModel::startNewSession,
            onDeleteSession = viewModel::deleteSession,
            onClearAll = viewModel::clearAllHistory,
        )
    }

    if (uiState.showSettingsDialog) {
        VoiceSettingsDialog(
            language = uiState.language,
            settings = uiState.voiceSettings,
            ttsStatus = uiState.ttsStatus,
            isLiveAiConnected = uiState.isLiveAiConnected,
            onToggleAutoSpeak = viewModel::toggleAutoSpeak,
            onSpeechRateChange = viewModel::updateSpeechRate,
            onPitchChange = viewModel::updatePitch,
            onTestVoice = viewModel::testSpeakCurrentVoice,
            onResetDefaults = viewModel::resetVoiceDefaults,
            onDismiss = viewModel::closeSettingsDialog,
        )
    }
}

@Composable
private fun EmptyReactorHero(
    language: AssistantLanguage,
    reactorState: ReactorState,
    rmsLevel: Float,
    onReactorTap: () -> Unit,
    onStarterTap: (String) -> Unit,
) {
    val isUrdu = language == AssistantLanguage.URDU
    val prompts = if (isUrdu) JarvisPersona.urduStarterPrompts else JarvisPersona.englishStarterPrompts

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(216.dp)
                .clickable(onClick = onReactorTap)
                .testTag("hero_reactor_tap"),
            contentAlignment = Alignment.Center,
        ) {
            ArcReactorCore(
                state = reactorState,
                rmsLevel = rmsLevel,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(if (isUrdu) R.string.hero_greeting_ur else R.string.hero_greeting_en),
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TextPrimary,
                fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.headlineSmall.fontFamily,
                letterSpacing = if (isUrdu) 0.sp else 1.2.sp,
                fontSize = if (isUrdu) 21.sp else 18.sp,
            ),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(if (isUrdu) R.string.hero_subtitle_ur else R.string.hero_subtitle_en),
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
            ),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(26.dp))

        // Quick starter chips row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            prompts.forEachIndexed { index, prompt ->
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(HudSurface.copy(alpha = 0.8f))
                        .border(1.dp, HudOutlineSubtle, RoundedCornerShape(18.dp))
                        .clickable { onStarterTap(prompt) }
                        .testTag("starter_chip_$index")
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextPrimary,
                            fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                            fontSize = if (isUrdu) 13.sp else 12.sp,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SampleModeNoticeStrip(
    language: AssistantLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUrdu = language == AssistantLanguage.URDU
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(AlertAmberContainer.copy(alpha = 0.72f))
            .border(0.8.dp, AlertAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("sample_mode_notice")
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = AlertAmber,
            modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(if (isUrdu) R.string.sample_notice_ur else R.string.sample_notice_en),
            style = MaterialTheme.typography.labelSmall.copy(
                color = AlertAmber,
                fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                fontSize = if (isUrdu) 11.sp else 10.sp,
                letterSpacing = if (isUrdu) 0.sp else 0.4.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlertNoticeBanner(
    message: String,
    isUrdu: Boolean,
    showVoicePopupAction: Boolean,
    showSettingsAction: Boolean,
    onVoicePopupClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(HudNavy.copy(alpha = 0.95f))
            .border(1.dp, AlertAmber.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = if (showVoicePopupAction || showSettingsAction) 6.dp else 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = AlertAmber,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextPrimary,
                    fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                ),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (showVoicePopupAction || showSettingsAction) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                if (showVoicePopupAction) {
                    TextButton(
                        onClick = onVoicePopupClick,
                        modifier = Modifier.testTag("banner_voice_popup_button"),
                    ) {
                        Text(
                            text = if (isUrdu) "گوگل وائس پاپ اپ کھولیں" else "Try Voice Popup",
                            color = ArcCyan,
                            fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                        )
                    }
                }
                if (showSettingsAction) {
                    TextButton(
                        onClick = onOpenSettingsClick,
                        modifier = Modifier.testTag("banner_open_settings_button"),
                    ) {
                        Text(
                            text = if (isUrdu) "سیٹنگز کھولیں" else "Open Settings",
                            color = ArcCyan,
                            fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudBackgroundBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        // Vertical atmospheric gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF06152B),
                    ObsidianDeep,
                    Color(0xFF040D1C),
                )
            )
        )

        // Subtle cyan center ambient glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    DeepReactorBlue.copy(alpha = 0.22f),
                    ArcCyan.copy(alpha = 0.05f),
                    Color.Transparent,
                ),
                center = Offset(size.width / 2f, size.height * 0.36f),
                radius = size.minDimension * 0.85f,
            ),
            radius = size.minDimension * 0.85f,
            center = Offset(size.width / 2f, size.height * 0.36f),
        )

        // Delicate holographic grid lines
        val step = 56.dp.toPx()
        val lineColor = ArcCyan.copy(alpha = 0.045f)
        var x = step
        while (x < size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = step
        while (y < size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }

        // Corner targeting brackets
        val pad = 16.dp.toPx()
        val len = 18.dp.toPx()
        val bracketColor = ArcCyan.copy(alpha = 0.25f)
        // Top-left
        drawLine(bracketColor, Offset(pad, pad), Offset(pad + len, pad), 2f)
        drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + len), 2f)
        // Top-right
        drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad - len, pad), 2f)
        drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + len), 2f)
        // Bottom-left
        drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad + len, size.height - pad), 2f)
        drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - len), 2f)
        // Bottom-right
        drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - len, size.height - pad), 2f)
        drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), 2f)
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Jarvis message", text))
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
