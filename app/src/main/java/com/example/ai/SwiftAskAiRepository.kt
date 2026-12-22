package com.example.ai

import android.util.Log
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
import kotlinx.coroutines.withTimeout

private const val TAG = "SwiftAskAiRepo"
private const val PRIMARY_TIMEOUT_MS = 18_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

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

enum class SpeedMode {
    TURBO_3S,
    DEEP
}

data class StreamResult(
    val fullText: String,
    val usedFallback: Boolean
)

class SwiftAskAiRepository {

    private val turboSystemInstruction = content {
        text(
            "You are SwiftAsk, an ultra-fast voice and text AI assistant built to answer in under 3 seconds. " +
                "Give direct, accurate, immediately useful answers in 1 to 3 crisp sentences (under 65 words) " +
                "unless the user explicitly asks for a detailed or step-by-step response. " +
                "Never start with filler like 'Sure!', 'Great question!', or 'Here is the answer'. " +
                "Lead immediately with the exact answer in plain, easy-to-read text without markdown clutter."
        )
    }

    private val deepSystemInstruction = content {
        text(
            "You are SwiftAsk, a fast and clear voice and text AI assistant. " +
                "Provide thorough, well-structured, accurate answers while staying crisp and scannable. " +
                "Lead with the key takeaway in the first sentence, then add helpful supporting details."
        )
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content,
        outputTokenLimit: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            maxOutputTokens = outputTokenLimit
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    // Ultra-low-latency primary for 3-second Turbo mode
    private val turboPrimaryModel by lazy {
        createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstruction = turboSystemInstruction,
            outputTokenLimit = 360
        )
    }

    // Failover for Turbo mode (gemini-4-hydrogen requires LOW, never MINIMAL; higher token cap shares with thinking)
    private val turboFallbackModel by lazy {
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemInstruction = turboSystemInstruction,
            outputTokenLimit = 1024
        )
    }

    // Primary for Deep mode
    private val deepPrimaryModel by lazy {
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemInstruction = deepSystemInstruction,
            outputTokenLimit = 2048
        )
    }

    // Failover for Deep mode
    private val deepFallbackModel by lazy {
        createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstruction = deepSystemInstruction,
            outputTokenLimit = 1200
        )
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

    suspend fun streamAnswer(
        question: String,
        history: List<Content>,
        speedMode: SpeedMode,
        knowledgeContext: String? = null,
        onAttemptReset: () -> Unit,
        onFirstToken: () -> Unit,
        onChunk: (accumulatedText: String) -> Unit
    ): StreamResult {
        val primary = when (speedMode) {
            SpeedMode.TURBO_3S -> turboPrimaryModel
            SpeedMode.DEEP -> deepPrimaryModel
        }
        val fallback = when (speedMode) {
            SpeedMode.TURBO_3S -> turboFallbackModel
            SpeedMode.DEEP -> deepFallbackModel
        }

        // Keep the complete conversation so details from older turns remain available to Gemini.
        // The previous 8-message cap caused the assistant to lose context after four exchanges.
        val conversationContext = history

        suspend fun executeOn(model: GenerativeModel): String {
            onAttemptReset()
            val accumulated = StringBuilder()
            var receivedFirst = false
            val contextualQuestion = if (knowledgeContext.isNullOrBlank()) question else buildString {
                append("Use the following user-provided reference information as the primary source for this topic. ")
                append("Answer only from it when relevant; do not invent missing requirements. If the answer is not in the reference, say so.\\n\\n")
                append("REFERENCE INFORMATION:\\n")
                append(knowledgeContext)
                append("\\n\\nUSER QUESTION:\\n")
                append(question)
            }
            val stream = if (conversationContext.isEmpty()) {
                model.generateContentStream(contextualQuestion)
            } else {
                model.startChat(history = conversationContext).sendMessageStream(contextualQuestion)
            }
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (!receivedFirst) {
                        receivedFirst = true
                        onFirstToken()
                    }
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            return accumulated.toString().trim()
        }

        try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) { executeOn(primary) }
            return StreamResult(fullText = text, usedFallback = false)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; switching to fallback", e)
        }

        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) { executeOn(fallback) }
        return StreamResult(fullText = fallbackText, usedFallback = true)
    }
}
