package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.AssistantLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "VoiceInputManager"
private const val SILENCE_TIMEOUT_MS = 1800L
private const val POSSIBLE_SILENCE_TIMEOUT_MS = 1400L

data class VoiceInputState(
    val isAvailable: Boolean = true,
    val isListening: Boolean = false,
    val isProcessing: Boolean = false,
    val rmsLevel: Float = 0f,
    val partialTranscript: String = "",
    val lastTranscript: String = "",
    val errorMessage: String? = null,
    val suggestSystemVoiceFallback: Boolean = false,
)

class VoiceInputManager(
    context: Context,
    private val onFinalTranscript: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var activeLanguage: AssistantLanguage = AssistantLanguage.ENGLISH
    private var hasDeliveredCurrentSession = false
    private var sessionPartialTranscript = ""
    private var activeSessionId = 0

    private val _state = MutableStateFlow(
        VoiceInputState(isAvailable = SpeechRecognizer.isRecognitionAvailable(appContext))
    )
    val state: StateFlow<VoiceInputState> = _state.asStateFlow()

    fun buildSystemVoiceIntent(language: AssistantLanguage): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (language == AssistantLanguage.URDU) {
                    "بولیں حضور، جاروس سن رہا ہے..."
                } else {
                    "Speak now, Jarvis is listening..."
                },
            )
        }

    fun isSystemVoiceActivityAvailable(language: AssistantLanguage): Boolean =
        buildSystemVoiceIntent(language).resolveActivity(appContext.packageManager) != null

    fun refreshAvailability(): Boolean {
        val available = SpeechRecognizer.isRecognitionAvailable(appContext)
        _state.value = _state.value.copy(isAvailable = available)
        return available
    }

    fun startListening(language: AssistantLanguage) {
        mainHandler.post {
            activeLanguage = language

            val hasMicPermission = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMicPermission) {
                _state.value = _state.value.copy(
                    isListening = false,
                    isProcessing = false,
                    rmsLevel = 0f,
                    errorMessage = if (language == AssistantLanguage.URDU) {
                        "مائیکروفون کی اجازت درکار ہے۔"
                    } else {
                        "Microphone permission is required for voice input."
                    },
                    suggestSystemVoiceFallback = false,
                )
                return@post
            }

            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _state.value = _state.value.copy(
                    isAvailable = false,
                    isListening = false,
                    isProcessing = false,
                    rmsLevel = 0f,
                    errorMessage = if (language == AssistantLanguage.URDU) {
                        "اس ڈیوائس پر ان لائن اسپیچ ریکگنیشن دستیاب نہیں۔ گوگل وائس بٹن استعمال کریں۔"
                    } else {
                        "Inline speech recognition is unavailable. Tap Voice Popup to speak."
                    },
                    suggestSystemVoiceFallback = isSystemVoiceActivityAvailable(language),
                )
                return@post
            }

            try {
                // Always destroy and recreate to avoid a wedged RecognitionService binder
                // that appears active but never converts speech to text.
                teardownRecognizerLocked()

                val sessionId = ++activeSessionId
                hasDeliveredCurrentSession = false
                sessionPartialTranscript = ""

                val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
                recognizer.setRecognitionListener(createListener(sessionId))
                speechRecognizer = recognizer

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.speechLocaleTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                        SILENCE_TIMEOUT_MS,
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                        POSSIBLE_SILENCE_TIMEOUT_MS,
                    )
                }

                _state.value = _state.value.copy(
                    isAvailable = true,
                    isListening = true,
                    isProcessing = false,
                    rmsLevel = 0.08f,
                    partialTranscript = "",
                    errorMessage = null,
                    suggestSystemVoiceFallback = false,
                )
                recognizer.startListening(intent)
                Log.d(TAG, "Started SpeechRecognizer session=$sessionId lang=${language.speechLocaleTag}")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                _state.value = _state.value.copy(
                    isListening = false,
                    isProcessing = false,
                    rmsLevel = 0f,
                    errorMessage = if (language == AssistantLanguage.URDU) {
                        "مائیکروفون شروع نہ ہو سکا۔ گوگل وائس پاپ اپ استعمال کریں۔"
                    } else {
                        "Unable to start microphone inline. Try Voice Popup or type below."
                    },
                    suggestSystemVoiceFallback = isSystemVoiceActivityAvailable(language),
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            val capturedPartial = sessionPartialTranscript.trim()
            val sessionId = activeSessionId
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping SpeechRecognizer", e)
            }
            _state.value = _state.value.copy(
                isListening = false,
                isProcessing = capturedPartial.isNotEmpty(),
                rmsLevel = 0f,
            )

            // Safety net: if RecognitionService fails to invoke onResults() after stopListening(),
            // promote the captured partial speech instead of silently discarding it.
            if (capturedPartial.isNotEmpty() && !hasDeliveredCurrentSession) {
                mainHandler.postDelayed({
                    if (sessionId == activeSessionId && !hasDeliveredCurrentSession) {
                        deliverTranscript(capturedPartial)
                    }
                }, 1200L)
            }
        }
    }

    fun handleSystemVoiceResult(transcript: String) {
        mainHandler.post {
            val clean = transcript.trim()
            if (clean.isNotEmpty()) {
                activeSessionId++
                hasDeliveredCurrentSession = true
                sessionPartialTranscript = ""
                _state.value = _state.value.copy(
                    isListening = false,
                    isProcessing = false,
                    rmsLevel = 0f,
                    partialTranscript = "",
                    lastTranscript = clean,
                    errorMessage = null,
                    suggestSystemVoiceFallback = false,
                )
                onFinalTranscript(clean)
            }
        }
    }

    fun reportSystemVoiceError(message: String) {
        _state.value = _state.value.copy(
            isListening = false,
            isProcessing = false,
            rmsLevel = 0f,
            errorMessage = message,
        )
    }

    fun clearError() {
        _state.value = _state.value.copy(
            errorMessage = null,
            suggestSystemVoiceFallback = false,
        )
    }

    fun destroy() {
        mainHandler.post {
            activeSessionId++
            teardownRecognizerLocked()
            sessionPartialTranscript = ""
            _state.value = _state.value.copy(
                isListening = false,
                isProcessing = false,
                rmsLevel = 0f,
                partialTranscript = "",
            )
        }
    }

    private fun teardownRecognizerLocked() {
        val current = speechRecognizer ?: return
        speechRecognizer = null
        try {
            current.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Error cancelling SpeechRecognizer", e)
        }
        try {
            current.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying SpeechRecognizer", e)
        }
    }

    private fun deliverTranscript(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || hasDeliveredCurrentSession) return
        hasDeliveredCurrentSession = true
        sessionPartialTranscript = ""
        _state.value = _state.value.copy(
            isListening = false,
            isProcessing = false,
            rmsLevel = 0f,
            partialTranscript = "",
            lastTranscript = text,
            errorMessage = null,
            suggestSystemVoiceFallback = false,
        )
        Log.d(TAG, "Delivered recognized transcript (${text.length} chars)")
        onFinalTranscript(text)
    }

    private fun extractBestResult(bundle: Bundle?): String {
        val matches = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        return matches.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
    }

    private fun createListener(sessionId: Int) = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (sessionId != activeSessionId) return
            Log.d(TAG, "onReadyForSpeech session=$sessionId")
            _state.value = _state.value.copy(
                isListening = true,
                isProcessing = false,
                errorMessage = null,
            )
        }

        override fun onBeginningOfSpeech() {
            if (sessionId != activeSessionId) return
            Log.d(TAG, "onBeginningOfSpeech session=$sessionId")
            _state.value = _state.value.copy(isListening = true)
        }

        override fun onRmsChanged(rmsdB: Float) {
            if (sessionId != activeSessionId) return
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.value = _state.value.copy(rmsLevel = normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            if (sessionId != activeSessionId) return
            Log.d(TAG, "onEndOfSpeech session=$sessionId partial='$sessionPartialTranscript'")
            _state.value = _state.value.copy(
                isListening = false,
                isProcessing = true,
                rmsLevel = 0f,
            )
        }

        override fun onError(error: Int) {
            if (sessionId != activeSessionId) return
            val fallbackPartial = sessionPartialTranscript.trim()
            Log.w(TAG, "onError session=$sessionId code=$error partial='$fallbackPartial'")

            // If partial speech was captured before a timeout/no-match error, use it.
            if (
                fallbackPartial.isNotEmpty() &&
                (error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_CLIENT)
            ) {
                deliverTranscript(fallbackPartial)
                teardownRecognizerLocked()
                return
            }

            val message = mapSpeechError(error, activeLanguage)
            val shouldSuggestPopup = error in setOf(
                SpeechRecognizer.ERROR_AUDIO,
                SpeechRecognizer.ERROR_CLIENT,
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                SpeechRecognizer.ERROR_SERVER,
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
            ) && isSystemVoiceActivityAvailable(activeLanguage)

            teardownRecognizerLocked()
            _state.value = _state.value.copy(
                isListening = false,
                isProcessing = false,
                rmsLevel = 0f,
                partialTranscript = "",
                errorMessage = message,
                suggestSystemVoiceFallback = shouldSuggestPopup && message != null,
            )
        }

        override fun onResults(results: Bundle?) {
            if (sessionId != activeSessionId) return
            val finalResult = extractBestResult(results)
            val textToUse = finalResult.ifBlank { sessionPartialTranscript.trim() }
            Log.d(TAG, "onResults session=$sessionId text='$textToUse'")
            teardownRecognizerLocked()
            if (textToUse.isNotEmpty()) {
                deliverTranscript(textToUse)
            } else {
                _state.value = _state.value.copy(
                    isListening = false,
                    isProcessing = false,
                    rmsLevel = 0f,
                    partialTranscript = "",
                    errorMessage = if (activeLanguage == AssistantLanguage.URDU) {
                        "کوئی لفظ واضح نہیں سنا گیا۔ دوبارہ کوشش کریں یا گوگل وائس پاپ اپ استعمال کریں۔"
                    } else {
                        "No words were recognized. Try again or tap Voice Popup."
                    },
                    suggestSystemVoiceFallback = isSystemVoiceActivityAvailable(activeLanguage),
                )
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (sessionId != activeSessionId) return
            val text = extractBestResult(partialResults)
            if (text.isNotEmpty()) {
                sessionPartialTranscript = text
                _state.value = _state.value.copy(
                    partialTranscript = text,
                    lastTranscript = text,
                )
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun mapSpeechError(error: Int, language: AssistantLanguage): String? =
        when (error) {
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (language == AssistantLanguage.URDU) {
                "کوئی آواز سنائی نہیں دی۔ دوبارہ بولیں یا گوگل وائس پاپ اپ استعمال کریں۔"
            } else {
                "No speech detected. Speak clearly, try again, or tap Voice Popup."
            }

            SpeechRecognizer.ERROR_AUDIO -> if (language == AssistantLanguage.URDU) {
                "آڈیو ریکارڈنگ میں مسئلہ پیش آیا۔"
            } else {
                "Audio recording error. Check microphone access or use Voice Popup."
            }

            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> if (language == AssistantLanguage.URDU) {
                "نیٹ ورک کنکشن درکار ہے۔ انٹرنیٹ چیک کریں یا نیچے ٹائپ کریں۔"
            } else {
                "Network error during speech recognition. Check connection or try Voice Popup."
            }

            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> if (language == AssistantLanguage.URDU) {
                "مائیکروفون کی اجازت درکار ہے۔"
            } else {
                "Microphone permission is required."
            }

            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> if (language == AssistantLanguage.URDU) {
                "اسپیچ سروس مصروف ہے، ایک لمحے بعد دوبارہ کوشش کریں۔"
            } else {
                "Speech service is busy. Wait a moment or tap Voice Popup."
            }

            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> if (language == AssistantLanguage.URDU) {
                "اس ڈیوائس پر اردو اسپیچ پیک دستیاب نہیں۔ گوگل وائس پاپ اپ آزمائیں۔"
            } else {
                "Selected speech language is unavailable. Try Voice Popup or download the speech pack."
            }

            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> if (language == AssistantLanguage.URDU) {
                "اسپیچ سرور سے رابطہ منقطع ہو گیا۔ دوبارہ کوشش کریں۔"
            } else {
                "Speech service disconnected. Please retry or tap Voice Popup."
            }

            SpeechRecognizer.ERROR_CLIENT -> null
            else -> if (language == AssistantLanguage.URDU) {
                "آواز سمجھنے میں دشواری ہوئی۔ براہ کرم دوبارہ کوشش کریں۔"
            } else {
                "Unable to recognize speech (code $error). Try Voice Popup or type below."
            }
        }
}
