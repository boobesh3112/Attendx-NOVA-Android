package com.attendx.nova.data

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

/**
 * Live Gemini assistant service backed by Firebase AI Logic (`Firebase.ai`) and App Check.
 *
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) as the primary model with automatic split-timeout
 * failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) on transient errors only.
 * Requires no embedded Gemini API key.
 */
class FirebaseNovaChatService : NovaChatService {

    companion object {
        private const val TAG = "NovaGeminiAI"
        private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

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
            "deadline exceeded"
        )

        private val SHARED_SYSTEM_INSTRUCTION = content {
            text(
                "You are Nova, the helpful AI assistant inside AttendX Nova (ClassRep Attendance Manager). " +
                    "Help class representatives calculate attendance recovery targets, draft clear notices for " +
                    "students or tutors, organize timetables, summarize academic schedules, and answer general study " +
                    "questions. Keep replies concise, practical, and friendly. " +
                    "Privacy rule: You do not automatically have access to the user's private student roster, " +
                    "names, phone numbers, or saved attendance logs—only refer to details the user explicitly shares " +
                    "in this chat. If a message begins with a companion style tag such as [Style: Aria], adopt that " +
                    "tone subtly without repeating the tag."
            )
        }

        internal fun isTransientAiFailure(e: Exception): Boolean {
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

        internal fun formatPromptWithPersona(request: NovaChatRequest): String {
            val style = CompanionStyle.fromId(request.companionId)
            return if (style.isEnabled) {
                "[Style: ${style.displayName} — ${style.roleLabel}] ${request.message}"
            } else {
                request.message
            }
        }
    }

    override val isBackendConfigured: Boolean = true
    override val statusLabel: String = "Gemini AI Ready"

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = SHARED_SYSTEM_INSTRUCTION
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400.
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    override suspend fun sendMessage(request: NovaChatRequest): NovaChatResult =
        sendMessageStreaming(request) {}

    override suspend fun sendMessageStreaming(
        request: NovaChatRequest,
        onPartialText: (String) -> Unit
    ): NovaChatResult {
        return try {
            val historyContents = request.history.map { (role, text) ->
                val geminiRole = if (role == ChatRole.USER) "user" else "model"
                content(geminiRole) { text(text) }
            }
            val prompt = formatPromptWithPersona(request)
            val fullText = runWithFallback { model ->
                val chat = model.startChat(history = historyContents)
                val accumulated = StringBuilder()
                chat.sendMessageStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (fullText.isBlank()) {
                NovaChatResult.InvalidResponse("Nova returned an empty response. Please try again.")
            } else {
                NovaChatResult.Success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Nova streaming timed out after fallback attempt", e)
            NovaChatResult.Timeout("Response timed out. Please check your connection and try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Gemini quota exceeded", e)
            NovaChatResult.RateLimited("AI usage limit reached right now. Please wait a moment and retry.")
        } catch (e: RequestTimeoutException) {
            Log.e(TAG, "Gemini request timed out", e)
            NovaChatResult.Timeout("Request timed out. Please try again.")
        } catch (e: ServerException) {
            Log.e(TAG, "Firebase AI Logic server error", e)
            val msg = e.message.orEmpty()
            when {
                msg.contains("app check", ignoreCase = true) || msg.contains("403") ->
                    NovaChatResult.Error("App Check verification failed. Please retry in a freshly installed build.")
                msg.contains("429") ->
                    NovaChatResult.RateLimited("Too many AI requests. Please wait a moment and try again.")
                else ->
                    NovaChatResult.Error(e.localizedMessage?.takeIf { it.isNotBlank() } ?: "AI service error. Please try again.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            NovaChatResult.Error(
                e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Could not reach Gemini AI right now."
            )
        }
    }
}
