package com.attendx.nova

import com.attendx.nova.data.BackendReachability
import com.attendx.nova.data.ChatMessageStatus
import com.attendx.nova.data.ChatRole
import com.attendx.nova.data.CompanionStyle
import com.attendx.nova.data.DeviceConnectivity
import com.attendx.nova.data.FirebaseNovaChatService
import com.attendx.nova.data.NetworkStatusMapper
import com.attendx.nova.data.NovaChatRepository
import com.attendx.nova.data.NovaChatRequest
import com.attendx.nova.data.NovaChatResult
import com.attendx.nova.data.NovaChatService
import com.attendx.nova.data.UnavailableNovaChatService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Fake test-only NovaChatService used strictly in unit tests (never shipped in src/main/).
 */
private class FakeNovaChatService(
    override val isBackendConfigured: Boolean = true,
    override val statusLabel: String = "Test Fake Backend",
    private val handler: suspend (NovaChatRequest, (String) -> Unit) -> NovaChatResult
) : NovaChatService {
    var capturedRequests = mutableListOf<NovaChatRequest>()

    constructor(
        isBackendConfigured: Boolean = true,
        statusLabel: String = "Test Fake Backend",
        simpleHandler: suspend (NovaChatRequest) -> NovaChatResult
    ) : this(isBackendConfigured, statusLabel, { req, _ -> simpleHandler(req) })

    override suspend fun sendMessage(request: NovaChatRequest): NovaChatResult {
        capturedRequests.add(request)
        return handler(request) {}
    }

    override suspend fun sendMessageStreaming(
        request: NovaChatRequest,
        onPartialText: (String) -> Unit
    ): NovaChatResult {
        capturedRequests.add(request)
        return handler(request, onPartialText)
    }
}

class NetworkAndChatTest {

    @Test
    fun networkStatusMapper_distinguishesOnlineDeviceFromUnconfiguredBackend() {
        val online = NetworkStatusMapper.fromCapabilities(
            hasActiveNetwork = true,
            hasInternet = true,
            isValidated = true,
            transportLabel = "Wi-Fi",
            checkedAtMs = 1_000L,
            backendConfigured = false
        )
        assertEquals(DeviceConnectivity.ONLINE, online.connectivity)
        assertEquals("Local Only", online.shortBadgeLabel)
        assertEquals(BackendReachability.NOT_CONFIGURED, online.backendStatus)
        assertTrue(online.detailedStatusSummary.contains("no cloud backend", ignoreCase = true))

        val offline = NetworkStatusMapper.fromCapabilities(
            hasActiveNetwork = false,
            hasInternet = false,
            isValidated = false,
            transportLabel = "None",
            checkedAtMs = 2_000L,
            backendConfigured = false
        )
        assertEquals(DeviceConnectivity.OFFLINE, offline.connectivity)
        assertEquals("Offline", offline.shortBadgeLabel)
        assertFalse(offline.isOnline)
    }

    @Test
    fun novaChat_requiresPrivacyConsentAndReturnsUnavailableByDefault() = runBlocking {
        val repo = NovaChatRepository(
            service = UnavailableNovaChatService(),
            isOnlineProvider = { true }
        )
        val blocked = repo.sendUserMessage("Hi Nova")
        assertTrue(blocked is NovaChatResult.Error)
        assertTrue(repo.state.value.messages.isEmpty())

        repo.setPrivacyAccepted(true)
        val unavailable = repo.sendUserMessage("How do streaks work?")
        assertTrue(unavailable is NovaChatResult.BackendUnavailable)
        assertEquals(1, repo.state.value.messages.size)
        assertEquals(ChatMessageStatus.FAILED, repo.state.value.messages.first().status)
    }

    @Test
    fun novaChat_successTimeoutCancellationAndRetryWithoutDuplicates() = runBlocking {
        var attempt = 0
        val fake = FakeNovaChatService { req ->
            attempt++
            when (attempt) {
                1 -> NovaChatResult.RateLimited("Rate limit hit")
                else -> NovaChatResult.Success("Echo: ${req.message}")
            }
        }
        val repo = NovaChatRepository(service = fake, isOnlineProvider = { true }, timeoutMs = 500L)
        repo.setPrivacyAccepted(true)

        val first = repo.sendUserMessage("Explain attendance")
        assertTrue(first is NovaChatResult.RateLimited)
        assertEquals(1, repo.state.value.messages.size)
        val msgId = repo.state.value.messages.first().id

        val retried = repo.retryMessage(msgId)
        assertTrue(retried is NovaChatResult.Success)
        // Must NOT duplicate the user message on retry!
        val userMessages = repo.state.value.messages.filter { it.role == ChatRole.USER }
        val assistantMessages = repo.state.value.messages.filter { it.role == ChatRole.ASSISTANT }
        assertEquals(1, userMessages.size)
        assertEquals(1, assistantMessages.size)
        assertEquals(ChatMessageStatus.DELIVERED, userMessages.first().status)
        assertNull(repo.state.value.bannerError)
        assertTrue(fake.capturedRequests.all { it.userConsentedExternalProcessing })
    }

    @Test
    fun novaChat_handlesOfflineTimeoutInvalidResponseAndCancellation() = runBlocking {
        var online = false
        val timeoutRepo = NovaChatRepository(
            service = FakeNovaChatService {
                delay(200L)
                NovaChatResult.Success("too late")
            },
            isOnlineProvider = { online },
            timeoutMs = 30L
        )
        timeoutRepo.setPrivacyAccepted(true)
        assertTrue(timeoutRepo.sendUserMessage("Offline check") is NovaChatResult.Offline)

        online = true
        assertTrue(timeoutRepo.sendUserMessage("Timeout check") is NovaChatResult.Timeout)

        val emptyReplyRepo = NovaChatRepository(
            service = FakeNovaChatService { NovaChatResult.Success("   ") },
            isOnlineProvider = { true }
        )
        emptyReplyRepo.setPrivacyAccepted(true)
        assertTrue(emptyReplyRepo.sendUserMessage("Empty reply") is NovaChatResult.InvalidResponse)

        val cancelRepo = NovaChatRepository(
            service = FakeNovaChatService { throw CancellationException("cancelled") },
            isOnlineProvider = { true }
        )
        cancelRepo.setPrivacyAccepted(true)
        try {
            cancelRepo.sendUserMessage("Cancel test")
            fail("Expected CancellationException to be rethrown for cooperative cancellation")
        } catch (_: CancellationException) {
            assertFalse(cancelRepo.state.value.isTyping)
            assertEquals("", cancelRepo.state.value.streamingText)
        }
    }

    @Test
    fun novaChat_streamsPartialTextAndClearsStreamingBufferOnCompletion() = runBlocking {
        val observedStreaming = mutableListOf<String>()
        lateinit var repo: NovaChatRepository
        repo = NovaChatRepository(
            service = FakeNovaChatService(
                handler = { req, onPartial ->
                    assertEquals(CompanionStyle.ARIA.id, req.companionId)
                    onPartial("Attend ")
                    observedStreaming.add(repo.state.value.streamingText)
                    onPartial("Attend 4 more classes.")
                    observedStreaming.add(repo.state.value.streamingText)
                    NovaChatResult.Success("Attend 4 more classes.")
                }
            ),
            isOnlineProvider = { true }
        )
        repo.setPrivacyAccepted(true)

        val result = repo.sendUserMessage("How many classes to reach 75%?", companionId = CompanionStyle.ARIA.id)
        assertTrue(result is NovaChatResult.Success)
        assertEquals(listOf("Attend ", "Attend 4 more classes."), observedStreaming)
        assertFalse(repo.state.value.isTyping)
        assertEquals("", repo.state.value.streamingText)
        assertEquals(2, repo.state.value.messages.size)
        assertEquals("Attend 4 more classes.", repo.state.value.messages.last().text)
    }

    @Test
    fun firebaseNovaChatService_formatsPersonaPromptAndRejectsNonTransientGenericErrors() {
        val styledReq = NovaChatRequest(
            requestId = "r1",
            message = "Draft a notice",
            userConsentedExternalProcessing = true,
            companionId = CompanionStyle.CYPHER.id
        )
        val styledPrompt = FirebaseNovaChatService.formatPromptWithPersona(styledReq)
        assertTrue(styledPrompt.startsWith("[Style: ${CompanionStyle.CYPHER.displayName}"))
        assertTrue(styledPrompt.endsWith("Draft a notice"))

        val unstyledReq = styledReq.copy(companionId = CompanionStyle.NONE.id)
        assertEquals("Draft a notice", FirebaseNovaChatService.formatPromptWithPersona(unstyledReq))

        assertFalse(FirebaseNovaChatService.isTransientAiFailure(IllegalStateException("App Check 403")))
        assertFalse(FirebaseNovaChatService.isTransientAiFailure(IllegalArgumentException("Bad request 400")))
    }
}
