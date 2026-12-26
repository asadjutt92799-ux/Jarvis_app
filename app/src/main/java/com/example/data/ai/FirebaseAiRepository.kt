package com.example.data.ai

import android.util.Log
import com.example.model.AssistantLanguage
import com.example.model.ChatMessage
import com.example.model.JarvisPersona
import com.example.model.MessageSender
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_HISTORY_TURNS = 20

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class FirebaseAiRepository : AiRepository {
    override val isLiveAiConnected: Boolean = true

    private val sharedSystemInstruction: Content by lazy {
        content { text(JarvisPersona.SYSTEM_INSTRUCTION.trim()) }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.6f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction,
        )

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen rejects ThinkingLevel.MINIMAL with HTTP 400; use LOW for fast responses.
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    override fun generateReply(
        history: List<ChatMessage>,
        userMessage: String,
        language: AssistantLanguage,
    ): Flow<AiReplyChunk> = flow {
        val chatHistory = buildPriorHistory(history, userMessage)
        val languageDirective = when (language) {
            AssistantLanguage.URDU ->
                "(Respond calmly and politely in natural Urdu script, concise enough for spoken Text-to-Speech.)\n"
            AssistantLanguage.ENGLISH ->
                "(Respond calmly and politely in clear English, concise enough for spoken Text-to-Speech.)\n"
        }
        val promptToSend = languageDirective + userMessage

        try {
            val fullText = runWithFallback(
                primary = primaryModel,
                fallback = fallbackModel,
            ) { model ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(promptToSend).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(
                            AiReplyChunk(
                                accumulatedText = buffer.toString(),
                                isComplete = false,
                                isSample = false,
                            )
                        )
                    }
                }
                buffer.toString().trim()
            }

            if (fullText.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response. Please try again.")
            }

            emit(
                AiReplyChunk(
                    accumulatedText = fullText,
                    isComplete = true,
                    isSample = false,
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out after fallback attempt", e)
            throw IllegalStateException(
                if (language == AssistantLanguage.URDU) {
                    "جواب آنے میں زیادہ وقت لگ گیا۔ براہ کرم دوبارہ کوشش کریں۔"
                } else {
                    "Gemini timed out while responding. Please try again."
                },
                e,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            throw e
        }
    }

    private fun buildPriorHistory(
        history: List<ChatMessage>,
        latestUserMessage: String,
    ): List<Content> {
        // The repository receives history after the latest user turn was saved to Room;
        // drop that trailing user message so startChat() + sendMessageStream() doesn't duplicate it.
        val trimmed = if (
            history.isNotEmpty() &&
            history.last().sender == MessageSender.USER &&
            history.last().content.trim() == latestUserMessage.trim()
        ) {
            history.dropLast(1)
        } else {
            history
        }

        return trimmed
            .takeLast(MAX_HISTORY_TURNS)
            .filter { it.content.isNotBlank() && !it.isSample }
            .map { msg ->
                val role = if (msg.sender == MessageSender.USER) "user" else "model"
                content(role = role) { text(msg.content) }
            }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; falling back to $FALLBACK_MODEL_NAME", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
