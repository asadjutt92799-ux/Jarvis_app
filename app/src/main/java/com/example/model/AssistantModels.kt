package com.example.model

enum class AssistantLanguage(
    val code: String,
    val speechLocaleTag: String,
    val displayLabel: String,
) {
    ENGLISH(
        code = "en",
        speechLocaleTag = "en-US",
        displayLabel = "EN",
    ),
    URDU(
        code = "ur",
        speechLocaleTag = "ur-PK",
        displayLabel = "اردو",
    );

    companion object {
        fun fromCode(code: String): AssistantLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class ReactorState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR,
}

enum class MessageSender {
    USER,
    ASSISTANT,
}

data class ChatMessage(
    val id: Long = 0L,
    val sessionId: Long,
    val sender: MessageSender,
    val content: String,
    val language: AssistantLanguage,
    val timestamp: Long = System.currentTimeMillis(),
    val isSample: Boolean = false,
)

data class ChatSessionSummary(
    val id: Long,
    val title: String,
    val language: AssistantLanguage,
    val preview: String,
    val messageCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
)

data class VoiceSettings(
    val autoSpeak: Boolean = true,
    val speechRate: Float = JarvisPersona.DEFAULT_SPEECH_RATE,
    val pitch: Float = JarvisPersona.DEFAULT_VOICE_PITCH,
)

data class TtsStatus(
    val isInitialized: Boolean = false,
    val englishAvailable: Boolean = false,
    val urduAvailable: Boolean = false,
    val activeVoiceName: String = "",
    val errorMessage: String? = null,
)

object JarvisPersona {
    const val DEFAULT_SPEECH_RATE = 0.93f
    const val DEFAULT_VOICE_PITCH = 0.84f

    const val SYSTEM_INSTRUCTION = """
        You are JARVIS, a calm, composed, intelligent male AI assistant inspired by a futuristic personal butler and systems analyst.
        Speak with quiet confidence, courtesy, clarity, and precision. Avoid hype, slang, or excessive emojis.
        Respond in the same language the user uses: fluent natural English or respectful, natural Urdu (with clean Urdu script).
        Keep spoken answers concise and easy to listen to via Text-to-Speech unless the user asks for deep detail.
    """

    val englishStarterPrompts = listOf(
        "Good evening, Jarvis",
        "Summarize today's focus plan",
        "Explain quantum computing simply",
        "Give me a calm productivity tip",
    )

    val urduStarterPrompts = listOf(
        "السلام علیکم جاروس",
        "آج کے دن کی منصوبہ بندی بتائیں",
        "مصنوعی ذہانت آسان الفاظ میں سمجھائیں",
        "پرسکون رہنے کا مشورہ دیں",
    )

    fun containsUrduScript(text: String): Boolean =
        text.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\uFB50'..'\uFDFF' || ch in '\uFE70'..'\uFEFF' }
}
