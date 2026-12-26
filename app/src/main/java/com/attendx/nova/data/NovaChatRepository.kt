package com.attendx.nova.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeout

data class NovaChatUiState(
    val messages: List<NovaChatMessage> = emptyList(),
    val isTyping: Boolean = false,
    val streamingText: String = "",
    val isOffline: Boolean = false,
    val backendConfigured: Boolean = false,
    val backendStatusLabel: String = "Backend Not Configured",
    val privacyAccepted: Boolean = false,
    val bannerError: String? = null,
    val pendingRetryMessageId: String? = null
)

/**
 * Manages Nova chat state, explicit privacy consent, offline checks, timeouts, cancellation,
 * live streaming text, and idempotent retry without duplicating user messages.
 */
class NovaChatRepository(
    private val service: NovaChatService,
    private val isOnlineProvider: () -> Boolean,
    private val timeoutMs: Long = 60_000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val _state = MutableStateFlow(
        NovaChatUiState(
            backendConfigured = service.isBackendConfigured,
            backendStatusLabel = service.statusLabel,
            isOffline = !isOnlineProvider()
        )
    )
    val state: StateFlow<NovaChatUiState> = _state.asStateFlow()

    fun setPrivacyAccepted(accepted: Boolean) {
        _state.update { it.copy(privacyAccepted = accepted) }
    }

    fun updateConnectivity(isOnline: Boolean) {
        _state.update { it.copy(isOffline = !isOnline) }
    }

    fun clearError() {
        _state.update { it.copy(bannerError = null) }
    }

    fun clearConversation() {
        _state.update {
            it.copy(
                messages = emptyList(),
                isTyping = false,
                streamingText = "",
                bannerError = null,
                pendingRetryMessageId = null
            )
        }
    }

    suspend fun sendUserMessage(
        rawText: String,
        companionId: String = CompanionStyle.ALEX.id
    ): NovaChatResult {
        val text = rawText.trim()
        if (text.isEmpty()) {
            return NovaChatResult.InvalidResponse("Enter a message before sending.")
        }
        if (!_state.value.privacyAccepted) {
            val msg = "Please acknowledge the privacy notice before sending messages."
            _state.update { it.copy(bannerError = msg) }
            return NovaChatResult.Error(msg)
        }
        val userMsg = NovaChatMessage(
            role = ChatRole.USER,
            text = text,
            timestampMs = clockMs(),
            status = ChatMessageStatus.SENDING
        )
        _state.update {
            it.copy(
                messages = it.messages + userMsg,
                isTyping = false,
                bannerError = null,
                pendingRetryMessageId = null
            )
        }
        return dispatchForExistingMessage(userMsg.id, text, companionId)
    }

    /** Retries a failed user message in-place without creating a duplicate message bubble. */
    suspend fun retryMessage(
        messageId: String,
        companionId: String = CompanionStyle.ALEX.id
    ): NovaChatResult {
        val existing = _state.value.messages.firstOrNull { it.id == messageId && it.role == ChatRole.USER }
            ?: return NovaChatResult.Error("Message not found for retry.")
        _state.update { st ->
            st.copy(
                messages = st.messages.map {
                    if (it.id == messageId) it.copy(status = ChatMessageStatus.SENDING, errorDetail = null, retryable = false) else it
                },
                bannerError = null,
                pendingRetryMessageId = null
            )
        }
        return dispatchForExistingMessage(existing.id, existing.text, companionId)
    }

    private suspend fun dispatchForExistingMessage(
        messageId: String,
        text: String,
        companionId: String
    ): NovaChatResult {
        val online = isOnlineProvider()
        _state.update { it.copy(isOffline = !online) }
        if (!online) {
            markFailed(messageId, "You appear to be offline. Check your connection and retry.", retryable = true)
            return NovaChatResult.Offline
        }

        if (!service.isBackendConfigured) {
            val unavailable = NovaChatResult.BackendUnavailable()
            markFailed(messageId, unavailable.message, retryable = true)
            return unavailable
        }

        val priorHistory = _state.value.messages
            .filter { it.id != messageId && it.status == ChatMessageStatus.DELIVERED }
            .takeLast(12)
            .map { it.role to it.text }

        val request = NovaChatRequest(
            requestId = messageId,
            message = text,
            history = priorHistory,
            userConsentedExternalProcessing = _state.value.privacyAccepted,
            companionId = companionId
        )

        _state.update { it.copy(isTyping = true, streamingText = "") }
        val result: NovaChatResult = try {
            withTimeout(timeoutMs) {
                service.sendMessageStreaming(request) { partial ->
                    if (partial.isNotEmpty()) {
                        _state.update { it.copy(streamingText = partial) }
                    }
                }
            }
        } catch (_: TimeoutCancellationException) {
            NovaChatResult.Timeout()
        } catch (e: CancellationException) {
            _state.update { it.copy(isTyping = false, streamingText = "") }
            throw e
        } catch (e: Exception) {
            NovaChatResult.Error(e.message ?: "Unexpected error communicating with Nova AI.")
        }

        _state.update { it.copy(isTyping = false, streamingText = "") }

        return when (result) {
            is NovaChatResult.Success -> {
                val reply = result.replyText.trim()
                if (reply.isEmpty()) {
                    val invalid = NovaChatResult.InvalidResponse("Nova returned an empty response.")
                    markFailed(messageId, invalid.message, retryable = true)
                    invalid
                } else {
                    val assistantMsg = NovaChatMessage(
                        role = ChatRole.ASSISTANT,
                        text = reply,
                        timestampMs = clockMs(),
                        status = ChatMessageStatus.DELIVERED
                    )
                    _state.update { st ->
                        st.copy(
                            messages = st.messages.map {
                                if (it.id == messageId) it.copy(status = ChatMessageStatus.DELIVERED, errorDetail = null, retryable = false) else it
                            } + assistantMsg,
                            bannerError = null,
                            pendingRetryMessageId = null
                        )
                    }
                    result
                }
            }
            NovaChatResult.Offline -> {
                _state.update { it.copy(isOffline = true) }
                markFailed(messageId, "Device went offline before a reply arrived.", retryable = true)
                result
            }
            is NovaChatResult.Timeout -> {
                markFailed(messageId, result.message, retryable = true)
                result
            }
            is NovaChatResult.RateLimited -> {
                markFailed(messageId, result.message, retryable = true)
                result
            }
            is NovaChatResult.InvalidResponse -> {
                markFailed(messageId, result.message, retryable = true)
                result
            }
            is NovaChatResult.BackendUnavailable -> {
                markFailed(messageId, result.message, retryable = true)
                result
            }
            NovaChatResult.Cancelled -> {
                markFailed(messageId, "Request cancelled.", retryable = true)
                result
            }
            is NovaChatResult.Error -> {
                markFailed(messageId, result.message, retryable = true)
                result
            }
        }
    }

    private fun markFailed(messageId: String, detail: String, retryable: Boolean) {
        _state.update { st ->
            st.copy(
                messages = st.messages.map {
                    if (it.id == messageId) it.copy(
                        status = ChatMessageStatus.FAILED,
                        errorDetail = detail,
                        retryable = retryable
                    ) else it
                },
                bannerError = detail,
                pendingRetryMessageId = if (retryable) messageId else null
            )
        }
    }
}
