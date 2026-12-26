package com.example.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.model.AssistantLanguage
import com.example.model.JarvisPersona
import com.example.model.TtsStatus
import com.example.model.VoiceSettings
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "VoiceOutputManager"

class VoiceOutputManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var initialized = false
    private var settings = VoiceSettings()
    private var currentLanguage = AssistantLanguage.ENGLISH

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private val _status = MutableStateFlow(TtsStatus())
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(appContext) { result ->
                mainHandler.post {
                    if (result == TextToSpeech.SUCCESS) {
                        initialized = true
                        tts?.setOnUtteranceProgressListener(progressListener)
                        val enAvailable = isLocaleSupported(Locale.UK) || isLocaleSupported(Locale.US)
                        val urAvailable = isLocaleSupported(Locale.forLanguageTag("ur-PK")) ||
                            isLocaleSupported(Locale.forLanguageTag("ur-IN"))
                        applyVoiceSettings(currentLanguage, settings)
                        _status.value = TtsStatus(
                            isInitialized = true,
                            englishAvailable = enAvailable,
                            urduAvailable = urAvailable,
                            activeVoiceName = tts?.voice?.name.orEmpty(),
                        )
                    } else {
                        initialized = false
                        Log.e(TAG, "TextToSpeech init failed with status=$result")
                        _status.value = TtsStatus(
                            isInitialized = false,
                            errorMessage = "Text-to-Speech engine failed to initialize on this device.",
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception creating TextToSpeech", e)
            _status.value = TtsStatus(
                isInitialized = false,
                errorMessage = e.localizedMessage ?: "Text-to-Speech unavailable.",
            )
        }
    }

    fun updateSettings(newSettings: VoiceSettings, language: AssistantLanguage) {
        settings = newSettings
        currentLanguage = language
        if (initialized) {
            applyVoiceSettings(language, newSettings)
        }
    }

    fun speak(text: String, language: AssistantLanguage, messageId: Long? = null) {
        val cleanText = sanitizeForSpeech(text)
        if (cleanText.isBlank()) return

        mainHandler.post {
            if (!initialized || tts == null) {
                Log.w(TAG, "TTS not ready yet; ignoring speak request")
                return@post
            }

            currentLanguage = language
            val resolvedLang = if (JarvisPersona.containsUrduScript(cleanText)) {
                AssistantLanguage.URDU
            } else {
                language
            }
            applyVoiceSettings(resolvedLang, settings)

            val utteranceId = if (messageId != null) "jarvis_msg_$messageId" else "jarvis_${System.currentTimeMillis()}"
            _speakingMessageId.value = messageId
            _isSpeaking.value = true
            tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    fun stop() {
        mainHandler.post {
            try {
                tts?.stop()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping TTS", e)
            }
            _isSpeaking.value = false
            _speakingMessageId.value = null
        }
    }

    fun shutdown() {
        mainHandler.post {
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (e: Exception) {
                Log.w(TAG, "Error shutting down TTS", e)
            } finally {
                tts = null
                initialized = false
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }
        }
    }

    private fun isLocaleSupported(locale: Locale): Boolean {
        val engine = tts ?: return false
        val availability = engine.isLanguageAvailable(locale)
        return availability >= TextToSpeech.LANG_AVAILABLE
    }

    private fun applyVoiceSettings(language: AssistantLanguage, voiceSettings: VoiceSettings) {
        val engine = tts ?: return
        engine.setSpeechRate(voiceSettings.speechRate.coerceIn(0.6f, 1.4f))
        engine.setPitch(voiceSettings.pitch.coerceIn(0.6f, 1.2f))

        val preferredLocales = if (language == AssistantLanguage.URDU) {
            listOf(Locale.forLanguageTag("ur-PK"), Locale.forLanguageTag("ur-IN"))
        } else {
            // Prefer refined British English first for a calm JARVIS tone, falling back to US English
            listOf(Locale.UK, Locale.US)
        }

        val chosenLocale = preferredLocales.firstOrNull { isLocaleSupported(it) } ?: Locale.US
        engine.language = chosenLocale

        val bestMaleVoice = findPreferredMaleVoice(engine, chosenLocale)
        if (bestMaleVoice != null) {
            engine.voice = bestMaleVoice
        }

        _status.value = _status.value.copy(
            activeVoiceName = engine.voice?.name.orEmpty(),
        )
    }

    private fun findPreferredMaleVoice(engine: TextToSpeech, targetLocale: Locale): Voice? {
        val voices = try {
            engine.voices ?: return null
        } catch (e: Exception) {
            return null
        }

        val matching = voices.filter { voice ->
            voice.locale.language.equals(targetLocale.language, ignoreCase = true) &&
                !voice.isNetworkConnectionRequired
        }.ifEmpty {
            voices.filter { voice ->
                voice.locale.language.equals(targetLocale.language, ignoreCase = true)
            }
        }

        if (matching.isEmpty()) return null

        val maleHints = listOf("male", "-iom", "-rjs", "-gbd", "-gbb", "-tpd", "-sfg", "david", "daniel", "george", "oliver", "arthur", "asad", "salman", "uzair")
        val femaleHints = listOf("female", "woman", "samantha", "karen", "victoria", "moira", "tessa", "-iol", "-iob", "-gba", "-gbc", "-tpc", "-tpf")

        val exactLocaleMatches = matching.filter {
            it.locale.country.equals(targetLocale.country, ignoreCase = true)
        }.ifEmpty { matching }

        return exactLocaleMatches.firstOrNull { voice ->
            val lower = voice.name.lowercase(Locale.ROOT)
            val hasMale = maleHints.any { it in lower } || voice.features?.contains("gender=male") == true
            val hasFemale = femaleHints.any { it in lower } || voice.features?.contains("gender=female") == true
            hasMale && !hasFemale
        } ?: exactLocaleMatches.firstOrNull { voice ->
            val lower = voice.name.lowercase(Locale.ROOT)
            femaleHints.none { it in lower }
        } ?: exactLocaleMatches.firstOrNull()
    }

    private fun sanitizeForSpeech(raw: String): String =
        raw
            .replace(Regex("\\[Sample[^\\]]*]\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\[نمونہ[^\\]]*]\\s*"), "")
            .replace(Regex("[*_`#]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            mainHandler.post { _isSpeaking.value = true }
        }

        override fun onDone(utteranceId: String?) {
            mainHandler.post {
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }
        }

        @Deprecated("Deprecated in API 21")
        override fun onError(utteranceId: String?) {
            mainHandler.post {
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            mainHandler.post {
                _isSpeaking.value = false
                _speakingMessageId.value = null
            }
        }
    }
}
