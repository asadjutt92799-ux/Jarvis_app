package com.example.data.local

import com.example.model.AssistantLanguage
import com.example.model.ChatMessage
import com.example.model.ChatSessionSummary
import com.example.model.MessageSender
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class ChatRepository(private val chatDao: ChatDao) {

    fun observeSessionSummaries(): Flow<List<ChatSessionSummary>> =
        combine(
            chatDao.observeSessions(),
            chatDao.observeAllMessages(),
        ) { sessions, messages ->
            val grouped = messages.groupBy { it.sessionId }
            sessions.map { session ->
                val sessionMsgs = grouped[session.id].orEmpty()
                val lastMsg = sessionMsgs.lastOrNull()
                ChatSessionSummary(
                    id = session.id,
                    title = session.title,
                    language = AssistantLanguage.fromCode(session.languageCode),
                    preview = lastMsg?.content?.take(90).orEmpty(),
                    messageCount = sessionMsgs.size,
                    createdAt = session.createdAt,
                    updatedAt = session.updatedAt,
                )
            }
        }

    fun observeMessages(sessionId: Long): Flow<List<ChatMessage>> =
        chatDao.observeMessagesForSession(sessionId).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getMessages(sessionId: Long): List<ChatMessage> =
        chatDao.getMessagesForSession(sessionId).map { it.toDomain() }

    suspend fun createSession(title: String, language: AssistantLanguage): Long {
        val now = System.currentTimeMillis()
        return chatDao.insertSession(
            ChatSessionEntity(
                title = title.trim().ifEmpty {
                    if (language == AssistantLanguage.URDU) "نئی گفتگو" else "New Session"
                },
                languageCode = language.code,
                createdAt = now,
                updatedAt = now,
            )
        )
    }

    suspend fun addMessage(
        sessionId: Long,
        sender: MessageSender,
        content: String,
        language: AssistantLanguage,
        isSample: Boolean,
        updateTitleIfFirstUserMessage: Boolean = false,
    ): Long {
        val now = System.currentTimeMillis()
        val id = chatDao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                sender = sender.name,
                content = content,
                languageCode = language.code,
                timestamp = now,
                isSample = isSample,
            )
        )
        if (updateTitleIfFirstUserMessage && sender == MessageSender.USER) {
            val cleanTitle = content.replace('\n', ' ').trim().take(42)
            chatDao.updateSessionTitleAndTime(sessionId, cleanTitle, now)
        } else {
            chatDao.touchSession(sessionId, now, language.code)
        }
        return id
    }

    suspend fun deleteSession(sessionId: Long) = chatDao.deleteSession(sessionId)

    suspend fun clearAll() = chatDao.deleteAllSessions()

    private fun ChatMessageEntity.toDomain(): ChatMessage =
        ChatMessage(
            id = id,
            sessionId = sessionId,
            sender = if (sender == MessageSender.USER.name) MessageSender.USER else MessageSender.ASSISTANT,
            content = content,
            language = AssistantLanguage.fromCode(languageCode),
            timestamp = timestamp,
            isSample = isSample,
        )
}
