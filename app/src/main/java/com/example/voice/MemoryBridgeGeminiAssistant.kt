package com.example.voice

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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

private const val TAG = "MemoryBridgeGemini"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

interface ConversationalAiProvider {
    suspend fun askStream(
        userPrompt: String,
        onPartialText: (String) -> Unit
    ): Result<String>
}

/**
 * Optional Gemini-powered conversational assistant using Firebase AI Logic (`Firebase.ai`)
 * with lazy model initialization, explicit thinkingConfig, streaming responses,
 * and automatic failover from gemini-4-hydrogen (LOW) to gemini-3.5-flash-lite (MINIMAL).
 *
 * Strictly forbids medical diagnosis, medicine dosage advice, or accessing private records.
 */
class MemoryBridgeGeminiAssistant : ConversationalAiProvider {

    private val sharedSystemInstruction = content {
        text(
            "You are MemoryBridge Assistant, a calm, patient, respectful companion designed specifically for people living with Alzheimer's disease and their family caregivers inside the MemoryBridge AI Android app. " +
                "Keep answers warm, clear, reassuring, dignified, and brief (2 to 4 short sentences) using plain everyday language. " +
                "Always speak to the user as a respected adult—never childish, never rushing, never shaming, and always welcoming repeated questions with warmth and patience. " +
                "STRICT SAFETY AND HONESTY RULES: " +
                "1) Never invent, guess, or fabricate personal memories, family members, addresses, or medical instructions. Only refer to facts the user explicitly provides or gently invite them to check their Life Story, Familiar Faces, or Medicines screens. " +
                "2) Never claim to diagnose, prevent, treat, or reverse Alzheimer's disease or dementia, and never suggest starting, stopping, or changing any medicine dosage. Always advise speaking with a doctor, pharmacist, or caregiver for medical questions. " +
                "3) Never claim emergency alerts guarantee emergency services response; for life-threatening emergencies advise calling local emergency services directly. " +
                "4) Do not ask for or store private diary contents, passwords, or sensitive health identifiers. " +
                "5) Help with gentle daily orientation, calm reassurance, explaining MemoryBridge features (Life Story, Familiar Faces, Medicines, Daily Routine, Diary, Brain Activities, Family Connections, Safe Places, Emergency SOS), and everyday questions."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_PHRASES.any { phrase -> phrase in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient failure; switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    override suspend fun askStream(
        userPrompt: String,
        onPartialText: (String) -> Unit
    ): Result<String> {
        val cleanPrompt = userPrompt.trim().take(600)
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter or speak a question first."))
        }
        return try {
            val fullReply = runWithFallback { model ->
                val builder = StringBuilder()
                model.generateContentStream(cleanPrompt).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        builder.append(piece)
                        onPartialText(builder.toString())
                    }
                }
                builder.toString().trim()
            }
            if (fullReply.isBlank()) {
                Result.failure(IllegalStateException("The AI assistant returned an empty response. Please try again."))
            } else {
                Result.success(fullReply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini assistant timed out", e)
            Result.failure(IllegalStateException("The AI assistant took too long to respond. App voice commands still work normally."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini assistant call failed", e)
            val raw = e.message?.takeIf { it.isNotBlank() } ?: "Unable to reach the AI assistant right now."
            Result.failure(IllegalStateException("AI Assistant unavailable: $raw"))
        }
    }
}
