package com.attendx.nova.data

import java.util.UUID

enum class ChatRole { USER, ASSISTANT }

enum class ChatMessageStatus {
    SENT,
    SENDING,
    DELIVERED,
    FAILED
}

data class NovaChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val status: ChatMessageStatus = ChatMessageStatus.DELIVERED,
    val errorDetail: String? = null,
    val retryable: Boolean = false
)

/**
 * Outgoing request payload sent to a Nova backend proxy.
 * By design this never automatically includes student names, attendance logs, or class rosters.
 */
data class NovaChatRequest(
    val requestId: String = UUID.randomUUID().toString(),
    val message: String,
    val history: List<Pair<ChatRole, String>> = emptyList(),
    val userConsentedExternalProcessing: Boolean = false,
    val companionId: String = CompanionStyle.ALEX.id
)

sealed interface NovaChatResult {
    data class Success(val replyText: String) : NovaChatResult
    data object Offline : NovaChatResult
    data class Timeout(val message: String = "The request timed out. Please try again.") : NovaChatResult
    data class RateLimited(val message: String = "Too many requests. Please wait a moment and retry.") : NovaChatResult
    data class InvalidResponse(val message: String = "Received an invalid response from the chat backend.") : NovaChatResult
    data class BackendUnavailable(
        val message: String = "Nova AI backend is not configured in this build. No API key is embedded in the app."
    ) : NovaChatResult
    data object Cancelled : NovaChatResult
    data class Error(val message: String) : NovaChatResult
}

/**
 * Service boundary for connecting Nova Chatbot to a secure HTTPS proxy backend.
 *
 * Expected future backend contract (server-side proxy holds the Gemini API key):
 * - Endpoint: POST https://<your-backend-host>/v1/nova/chat
 * - Headers: Content-Type: application/json, Authorization: Bearer <user-session-token>
 * - Request JSON: { "requestId": "uuid", "message": "string", "history": [{"role":"user|assistant","text":"..."}] }
 * - Success JSON (200): { "reply": "string" }
 * - Errors: 401/403 (auth), 429 (rate limited), 5xx (unavailable/error), 400 (invalid payload).
 */
interface NovaChatService {
    val isBackendConfigured: Boolean
    val statusLabel: String
    suspend fun sendMessage(request: NovaChatRequest): NovaChatResult
    suspend fun sendMessageStreaming(
        request: NovaChatRequest,
        onPartialText: (String) -> Unit
    ): NovaChatResult = sendMessage(request)
}

/**
 * Default production binding when no server-side Gemini proxy exists in the repository.
 * Refuses to fabricate AI replies and never embeds credentials in the APK.
 */
class UnavailableNovaChatService : NovaChatService {
    override val isBackendConfigured: Boolean = false
    override val statusLabel: String = "Backend Not Configured"

    override suspend fun sendMessage(request: NovaChatRequest): NovaChatResult {
        return NovaChatResult.BackendUnavailable()
    }
}
