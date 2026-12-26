package com.example.ui

import android.app.Application
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiRepository
import com.example.data.ai.FirebaseAiRepository
import com.example.data.local.ChatRepository
import com.example.data.local.JarvisDatabase
import com.example.model.AssistantLanguage
import com.example.model.ChatMessage
import com.example.model.ChatSessionSummary
import com.example.model.JarvisPersona
import com.example.model.MessageSender
import com.example.model.ReactorState
import com.example.model.TtsStatus
import com.example.model.VoiceSettings
import com.example.voice.VoiceInputManager
import com.example.voice.VoiceInputState
import com.example.voice.VoiceOutputManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "JarvisViewModel"

data class JarvisUiState(
    val language: AssistantLanguage = AssistantLanguage.ENGLISH,
    val activeSessionId: Long? = null,
    val messages: List<ChatMessage> = emptyList(),
    val sessions: List<ChatSessionSummary> = emptyList(),
    val streamingAssistantText: String? = null,
    val isGenerating: Boolean = false,
    val draftInput: String = "",
    val voiceSettings: VoiceSettings = VoiceSettings(),
    val voiceInput: VoiceInputState = VoiceInputState(),
    val ttsStatus: TtsStatus = TtsStatus(),
    val isSpeaking: Boolean = false,
    val speakingMessageId: Long? = null,
    val isLiveAiConnected: Boolean = false,
    val showHistorySheet: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val transientBanner: String? = null,
    val showOpenAppSettingsAction: Boolean = false,
) {
    val reactorState: ReactorState
        get() = when {
            voiceInput.isListening || voiceInput.isProcessing -> ReactorState.LISTENING
            isGenerating -> ReactorState.THINKING
            isSpeaking -> ReactorState.SPEAKING
            !voiceInput.errorMessage.isNullOrBlank() || !transientBanner.isNullOrBlank() -> ReactorState.ERROR
            else -> ReactorState.IDLE
        }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class JarvisViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val database = JarvisDatabase.getInstance(application)
    private val chatRepository = ChatRepository(database.chatDao())
    private val aiRepository: AiRepository = FirebaseAiRepository()

    private val voiceOutputManager = VoiceOutputManager(application)
    private val voiceInputManager = VoiceInputManager(application) { transcript ->
        handleRecognizedVoiceCommand(transcript)
    }

    private val _language = MutableStateFlow(AssistantLanguage.ENGLISH)
    private val _activeSessionId = MutableStateFlow<Long?>(null)
    private val _streamingText = MutableStateFlow<String?>(null)
    private val _isGenerating = MutableStateFlow(false)
    private val _draftInput = MutableStateFlow("")
    private val _voiceSettings = MutableStateFlow(VoiceSettings())
    private val _showHistorySheet = MutableStateFlow(false)
    private val _showSettingsDialog = MutableStateFlow(false)
    private val _transientBanner = MutableStateFlow<String?>(null)
    private val _showOpenAppSettingsAction = MutableStateFlow(false)

    private var generationJob: Job? = null

    private val sessionsFlow: StateFlow<List<ChatSessionSummary>> =
        chatRepository.observeSessionSummaries()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = emptyList(),
            )

    private val activeMessagesFlow: StateFlow<List<ChatMessage>> =
        _activeSessionId
            .flatMapLatest { sessionId ->
                if (sessionId == null) flowOf(emptyList())
                else chatRepository.observeMessages(sessionId)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = emptyList(),
            )

    private val baseControlsFlow = combine(
        _language,
        _activeSessionId,
        _streamingText,
        _isGenerating,
        _draftInput,
    ) { lang, sessionId, stream, generating, draft ->
        ControlsSlice(lang, sessionId, stream, generating, draft)
    }

    private val overlaysFlow = combine(
        _voiceSettings,
        _showHistorySheet,
        _showSettingsDialog,
        _transientBanner,
        _showOpenAppSettingsAction,
    ) { settings, showHistory, showSettings, banner, openSettings ->
        OverlaysSlice(settings, showHistory, showSettings, banner, openSettings)
    }

    private val voiceFlow = combine(
        voiceInputManager.state,
        voiceOutputManager.status,
        voiceOutputManager.isSpeaking,
        voiceOutputManager.speakingMessageId,
    ) { input, ttsStatus, speaking, speakingId ->
        VoiceSlice(input, ttsStatus, speaking, speakingId)
    }

    val uiState: StateFlow<JarvisUiState> = combine(
        baseControlsFlow,
        overlaysFlow,
        voiceFlow,
        activeMessagesFlow,
        sessionsFlow,
    ) { controls, overlays, voice, messages, sessions ->
        JarvisUiState(
            language = controls.language,
            activeSessionId = controls.activeSessionId,
            messages = messages,
            sessions = sessions,
            streamingAssistantText = controls.streamingText,
            isGenerating = controls.isGenerating,
            draftInput = controls.draftInput,
            voiceSettings = overlays.voiceSettings,
            voiceInput = voice.voiceInput,
            ttsStatus = voice.ttsStatus,
            isSpeaking = voice.isSpeaking,
            speakingMessageId = voice.speakingMessageId,
            isLiveAiConnected = aiRepository.isLiveAiConnected,
            showHistorySheet = overlays.showHistory,
            showSettingsDialog = overlays.showSettings,
            transientBanner = overlays.banner,
            showOpenAppSettingsAction = overlays.openAppSettings,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = JarvisUiState(isLiveAiConnected = aiRepository.isLiveAiConnected),
    )

    init {
        voiceOutputManager.updateSettings(_voiceSettings.value, _language.value)
        // Restore the most recent session if one exists so chat history feels instant
        viewModelScope.launch {
            sessionsFlow.collect { list ->
                if (_activeSessionId.value == null && list.isNotEmpty()) {
                    _activeSessionId.value = list.first().id
                }
            }
        }
    }

    fun setLanguage(language: AssistantLanguage) {
        if (_language.value == language) return
        _language.value = language
        _transientBanner.value = null
        voiceInputManager.clearError()
        if (voiceInputManager.state.value.isListening) {
            voiceInputManager.stopListening()
        }
        voiceOutputManager.stop()
        voiceOutputManager.updateSettings(_voiceSettings.value, language)
    }

    fun updateDraftInput(value: String) {
        _draftInput.value = value
    }

    fun startVoiceListening() {
        _transientBanner.value = null
        _showOpenAppSettingsAction.value = false
        voiceInputManager.clearError()
        voiceOutputManager.stop()
        voiceInputManager.startListening(_language.value)
    }

    fun stopVoiceListening() {
        voiceInputManager.stopListening()
    }

    fun buildSystemVoiceIntent(): Intent =
        voiceInputManager.buildSystemVoiceIntent(_language.value)

    fun isSystemVoiceAvailable(): Boolean =
        voiceInputManager.isSystemVoiceActivityAvailable(_language.value)

    fun onSystemVoiceResult(transcript: String) {
        _transientBanner.value = null
        _showOpenAppSettingsAction.value = false
        voiceOutputManager.stop()
        voiceInputManager.handleSystemVoiceResult(transcript)
    }

    fun onSystemVoiceError(message: String) {
        voiceInputManager.reportSystemVoiceError(message)
    }

    fun onMicPermissionDenied(permanentlyDenied: Boolean = false) {
        _showOpenAppSettingsAction.value = permanentlyDenied
        _transientBanner.value = if (_language.value == AssistantLanguage.URDU) {
            if (permanentlyDenied) {
                "مائیکروفون کی اجازت مستقل طور پر بند ہے۔ سیٹنگز میں جا کر آن کریں۔"
            } else {
                "مائیکروفون کی اجازت درکار ہے۔ آپ نیچے ٹائپ کر کے بات کر سکتے ہیں۔"
            }
        } else {
            if (permanentlyDenied) {
                "Microphone permission is blocked. Open App Settings to enable it."
            } else {
                "Microphone permission is required for voice input. You can still type below."
            }
        }
    }

    private fun handleRecognizedVoiceCommand(transcript: String) {
        val clean = transcript.trim()
        if (clean.isEmpty()) return
        if (_isGenerating.value) {
            // Preserve recognized text visibly in the input box instead of silently dropping it
            _draftInput.value = clean
            _transientBanner.value = if (_language.value == AssistantLanguage.URDU) {
                "پہلا جواب مکمل ہو رہا ہے — آپ کی آواز نیچے لکھ دی گئی ہے۔"
            } else {
                "Still finishing the previous reply — your recognized text is ready below."
            }
        } else {
            sendMessage(clean)
        }
    }

    fun clearBanner() {
        _transientBanner.value = null
        _showOpenAppSettingsAction.value = false
        voiceInputManager.clearError()
    }

    fun toggleAutoSpeak() {
        val updated = _voiceSettings.value.copy(autoSpeak = !_voiceSettings.value.autoSpeak)
        _voiceSettings.value = updated
        if (!updated.autoSpeak) {
            voiceOutputManager.stop()
        }
        voiceOutputManager.updateSettings(updated, _language.value)
    }

    fun updateSpeechRate(rate: Float) {
        val updated = _voiceSettings.value.copy(speechRate = rate.coerceIn(0.65f, 1.3f))
        _voiceSettings.value = updated
        voiceOutputManager.updateSettings(updated, _language.value)
    }

    fun updatePitch(pitch: Float) {
        val updated = _voiceSettings.value.copy(pitch = pitch.coerceIn(0.65f, 1.15f))
        _voiceSettings.value = updated
        voiceOutputManager.updateSettings(updated, _language.value)
    }

    fun resetVoiceDefaults() {
        val updated = VoiceSettings()
        _voiceSettings.value = updated
        voiceOutputManager.updateSettings(updated, _language.value)
    }

    fun testSpeakCurrentVoice() {
        val phrase = if (_language.value == AssistantLanguage.URDU) {
            "جی حضور، جاروس کا وائس سسٹم پُرسکون انداز میں تیار ہے۔"
        } else {
            "At your service, sir. All voice systems are calibrated and ready."
        }
        voiceOutputManager.speak(phrase, _language.value, messageId = null)
    }

    fun speakMessage(message: ChatMessage) {
        if (voiceOutputManager.speakingMessageId.value == message.id && voiceOutputManager.isSpeaking.value) {
            voiceOutputManager.stop()
        } else {
            voiceOutputManager.speak(message.content, message.language, messageId = message.id)
        }
    }

    fun stopSpeaking() {
        voiceOutputManager.stop()
    }

    fun openHistorySheet() {
        _showHistorySheet.value = true
    }

    fun closeHistorySheet() {
        _showHistorySheet.value = false
    }

    fun openSettingsDialog() {
        _showSettingsDialog.value = true
    }

    fun closeSettingsDialog() {
        _showSettingsDialog.value = false
    }

    fun startNewSession() {
        generationJob?.cancel()
        _isGenerating.value = false
        _streamingText.value = null
        _transientBanner.value = null
        voiceOutputManager.stop()
        voiceInputManager.stopListening()
        _activeSessionId.value = null
        _showHistorySheet.value = false
    }

    fun selectSession(sessionId: Long) {
        generationJob?.cancel()
        _isGenerating.value = false
        _streamingText.value = null
        _transientBanner.value = null
        voiceOutputManager.stop()
        _activeSessionId.value = sessionId
        _showHistorySheet.value = false
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            if (_activeSessionId.value == sessionId) {
                generationJob?.cancel()
                _isGenerating.value = false
                _streamingText.value = null
                voiceOutputManager.stop()
                _activeSessionId.value = null
            }
            chatRepository.deleteSession(sessionId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            generationJob?.cancel()
            _isGenerating.value = false
            _streamingText.value = null
            voiceOutputManager.stop()
            _activeSessionId.value = null
            chatRepository.clearAll()
            _showHistorySheet.value = false
        }
    }

    fun sendMessage(rawText: String = _draftInput.value) {
        val text = rawText.trim()
        if (text.isEmpty() || _isGenerating.value) return

        _draftInput.value = ""
        _transientBanner.value = null
        voiceInputManager.clearError()
        voiceOutputManager.stop()

        val messageLanguage = if (JarvisPersona.containsUrduScript(text)) {
            AssistantLanguage.URDU
        } else {
            _language.value
        }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _isGenerating.value = true
            _streamingText.value = ""
            try {
                var sessionId = _activeSessionId.value
                val isFirstMessage: Boolean
                if (sessionId == null) {
                    sessionId = chatRepository.createSession(
                        title = text.replace('\n', ' ').take(42),
                        language = messageLanguage,
                    )
                    _activeSessionId.value = sessionId
                    isFirstMessage = true
                } else {
                    isFirstMessage = chatRepository.getMessages(sessionId).isEmpty()
                }

                chatRepository.addMessage(
                    sessionId = sessionId,
                    sender = MessageSender.USER,
                    content = text,
                    language = messageLanguage,
                    isSample = false,
                    updateTitleIfFirstUserMessage = isFirstMessage,
                )

                val historySnapshot = chatRepository.getMessages(sessionId)
                var finalReply = ""
                var replyIsSample = !aiRepository.isLiveAiConnected

                aiRepository.generateReply(
                    history = historySnapshot,
                    userMessage = text,
                    language = messageLanguage,
                ).collect { chunk ->
                    _streamingText.value = chunk.accumulatedText
                    finalReply = chunk.accumulatedText
                    replyIsSample = chunk.isSample
                }

                if (finalReply.isNotBlank()) {
                    val savedId = chatRepository.addMessage(
                        sessionId = sessionId,
                        sender = MessageSender.ASSISTANT,
                        content = finalReply,
                        language = messageLanguage,
                        isSample = replyIsSample,
                    )
                    _streamingText.value = null
                    _isGenerating.value = false

                    if (_voiceSettings.value.autoSpeak) {
                        voiceOutputManager.speak(finalReply, messageLanguage, messageId = savedId)
                    }
                } else {
                    _streamingText.value = null
                    _isGenerating.value = false
                }
            } catch (e: CancellationException) {
                _streamingText.value = null
                _isGenerating.value = false
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generating assistant reply", e)
                _streamingText.value = null
                _isGenerating.value = false
                _transientBanner.value = e.localizedMessage ?: "Unable to process message."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        generationJob?.cancel()
        voiceInputManager.destroy()
        voiceOutputManager.shutdown()
    }

    private data class ControlsSlice(
        val language: AssistantLanguage,
        val activeSessionId: Long?,
        val streamingText: String?,
        val isGenerating: Boolean,
        val draftInput: String,
    )

    private data class OverlaysSlice(
        val voiceSettings: VoiceSettings,
        val showHistory: Boolean,
        val showSettings: Boolean,
        val banner: String?,
        val openAppSettings: Boolean,
    )

    private data class VoiceSlice(
        val voiceInput: VoiceInputState,
        val ttsStatus: TtsStatus,
        val isSpeaking: Boolean,
        val speakingMessageId: Long?,
    )
}
