package com.attendx.nova

import com.attendx.nova.data.BackendReachability
import com.attendx.nova.data.ChatMessageStatus
import com.attendx.nova.data.ChatRole
import com.attendx.nova.data.DeviceConnectivity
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
import org.junit.Test

/**
 * Fake test-only NovaChatService used strictly in unit tests (never shipped in src/main/).
 */
private class FakeNovaChatService(
    override val isBackendConfigured: Boolean = true,
    override val statusLabel: String = "Test Fake Backend",
    private val handler: suspend (NovaChatRequest) -> NovaChatResult
) : NovaChatService {
    var capturedRequests = mutableListOf<NovaChatRequest>()
    override suspend fun sendMessage(request: NovaChatRequest): NovaChatResult {
        capturedRequests.add(request)
        return handler(request)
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
        assertTrue(cancelRepo.sendUserMessage("Cancel test") is NovaChatResult.Cancelled)
    }
}
