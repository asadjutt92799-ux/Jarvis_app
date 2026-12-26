package com.example.data.ai

import com.example.model.AssistantLanguage
import com.example.model.ChatMessage
import kotlinx.coroutines.flow.Flow

data class AiReplyChunk(
    val accumulatedText: String,
    val isComplete: Boolean,
    val isSample: Boolean,
)

/**
 * Single AI brain contract for JARVIS.
 *
 * When Firebase AI Logic is enabled, swap [PlaceholderAiRepository] for a
 * Firebase-backed implementation using [com.example.model.JarvisPersona.SYSTEM_INSTRUCTION].
 */
interface AiRepository {
    val isLiveAiConnected: Boolean

    fun generateReply(
        history: List<ChatMessage>,
        userMessage: String,
        language: AssistantLanguage,
    ): Flow<AiReplyChunk>
}
