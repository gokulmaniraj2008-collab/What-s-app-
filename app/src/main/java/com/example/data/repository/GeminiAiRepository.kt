package com.example.data.repository

import android.util.Log
import com.example.data.model.AiSettings
import com.example.data.model.AiTone
import com.example.data.model.ChatMessage
import com.example.data.model.KnowledgeEntry
import com.example.data.model.LanguagePreference
import com.example.data.model.MessageSender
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

sealed interface AiStreamEvent {
    data class Chunk(val accumulatedText: String, val modelName: String) : AiStreamEvent
    data class Completed(val fullText: String, val modelName: String) : AiStreamEvent
}

class GeminiAiRepository {
    companion object {
        private const val TAG = "GeminiAiRepo"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MIN_REQUEST_INTERVAL_MS = 1_500L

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
    }

    @Volatile
    private var lastRequestTimestampMs: Long = 0L

    private fun buildSystemInstruction(
        settings: AiSettings,
        language: LanguagePreference,
        knowledgeBase: List<KnowledgeEntry>
    ): Content {
        val tone = AiTone.fromRaw(settings.tone)
        val langInstruction = when (language) {
            LanguagePreference.ENGLISH ->
                "Reply strictly in clear, natural English."
            LanguagePreference.TAMIL ->
                "Reply strictly in natural, polite Tamil script (தமிழ்). Avoid unnecessary English words unless referring to product names or technical terms."
            LanguagePreference.TANGLISH ->
                "Reply in natural Tanglish (conversational Tamil written in English/Latin letters, e.g., 'Vanakkam! Epdi help pannalam?'). Keep it warm and easy to read."
            LanguagePreference.AUTO ->
                "Detect the user's language (English, Tamil script தமிழ், or Tanglish/Romanized Tamil) and reply in the exact same language and script."
        }

        val toneInstruction = when (tone) {
            AiTone.PROFESSIONAL -> "Maintain a courteous, professional customer-support tone."
            AiTone.FRIENDLY -> "Maintain a warm, approachable, helpful assistant tone."
            AiTone.CONCISE -> "Be direct, crisp, and ultra-concise."
        }

        val activeKb = if (settings.useKnowledgeBase) {
            knowledgeBase.filter { it.enabled }.take(15)
        } else {
            emptyList()
        }

        val kbBlock = if (activeKb.isNotEmpty()) {
            buildString {
                appendLine("\n\nBusiness Knowledge Base (prioritize these verified facts when answering):")
                activeKb.forEach { entry ->
                    appendLine("- [${entry.category}] ${entry.title}: ${entry.content}")
                }
            }
        } else {
            ""
        }

        val customPrompt = settings.systemPrompt.trim()
        val sentenceCap = settings.maxReplySentences.coerceIn(1L, 10L)

        val fullPrompt = buildString {
            appendLine(customPrompt.ifBlank {
                "You are Relay Desk, a helpful AI customer support and WhatsApp assistant."
            })
            appendLine("Language Rule: $langInstruction")
            appendLine("Tone Rule: $toneInstruction")
            appendLine("Length Guidance: Keep typical replies within about $sentenceCap sentences unless the user explicitly asks for detailed steps.")
            appendLine("Honesty Rule: Never fabricate order numbers, pricing, or policies not present in the conversation or Knowledge Base. If unsure, ask a brief clarifying question.")
            append(kbBlock)
        }

        return content { text(fullPrompt) }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemInstruction
        )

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

    fun streamReply(
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        settings: AiSettings,
        language: LanguagePreference,
        knowledgeBase: List<KnowledgeEntry>
    ): Flow<AiStreamEvent> = flow {
        val now = System.currentTimeMillis()
        val elapsed = now - lastRequestTimestampMs
        if (elapsed < MIN_REQUEST_INTERVAL_MS) {
            throw IllegalStateException("Please wait a moment before sending another AI request (free-tier rate protection).")
        }
        lastRequestTimestampMs = now

        val sysInstruction = buildSystemInstruction(settings, language, knowledgeBase)
        val primaryModel by lazy {
            createModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysInstruction)
        }
        val fallbackModel by lazy {
            createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysInstruction)
        }

        val chatHistory = historyMessages
            .filter {
                val sender = MessageSender.fromRaw(it.sender)
                (sender == MessageSender.USER || sender == MessageSender.CONTACT || sender == MessageSender.AI) &&
                    it.content.isNotBlank()
            }
            .takeLast(20)
            .map { msg ->
                val role = if (MessageSender.fromRaw(msg.sender) == MessageSender.AI) "model" else "user"
                content(role) { text(msg.content) }
            }

        suspend fun executeAttempt(model: GenerativeModel, modelLabel: String, timeoutMs: Long): String {
            return withTimeout(timeoutMs) {
                val chat = model.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(AiStreamEvent.Chunk(accumulated.toString(), modelLabel))
                    }
                }
                accumulated.toString()
            }
        }

        var usedModel = PRIMARY_MODEL
        val finalReply = try {
            executeAttempt(primaryModel, PRIMARY_MODEL, PRIMARY_TIMEOUT_MS)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            usedModel = FALLBACK_MODEL
            executeAttempt(fallbackModel, FALLBACK_MODEL, FALLBACK_TIMEOUT_MS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL", e)
            usedModel = FALLBACK_MODEL
            executeAttempt(fallbackModel, FALLBACK_MODEL, FALLBACK_TIMEOUT_MS)
        }

        if (finalReply.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }
        emit(AiStreamEvent.Completed(finalReply, usedModel))
    }
}
