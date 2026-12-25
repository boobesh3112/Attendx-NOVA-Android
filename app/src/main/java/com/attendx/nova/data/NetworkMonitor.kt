package com.attendx.nova.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DeviceConnectivity {
    CHECKING,
    ONLINE,
    OFFLINE,
    ERROR
}

enum class BackendReachability(val label: String) {
    NOT_CONFIGURED("Backend Not Configured"),
    OFFLINE("Unavailable Offline"),
    REACHABLE("Reachable")
}

data class NetworkStatusState(
    val connectivity: DeviceConnectivity = DeviceConnectivity.CHECKING,
    val transportLabel: String = "Checking…",
    val isValidatedInternet: Boolean = false,
    val backendStatus: BackendReachability = BackendReachability.NOT_CONFIGURED,
    val lastCheckedMs: Long = 0L,
    val errorMessage: String? = null
) {
    val isOnline: Boolean get() = connectivity == DeviceConnectivity.ONLINE

    val shortBadgeLabel: String
        get() = when (connectivity) {
            DeviceConnectivity.ONLINE -> "Local Only"
            DeviceConnectivity.OFFLINE -> "Offline"
            DeviceConnectivity.CHECKING -> "Checking"
            DeviceConnectivity.ERROR -> "Status Error"
        }

    val detailedStatusSummary: String
        get() = when (connectivity) {
            DeviceConnectivity.ONLINE -> "Device connected ($transportLabel). AttendX Nova runs locally — no cloud backend is configured."
            DeviceConnectivity.OFFLINE -> "No active network detected. All local attendance, roster, and timetable data stay available."
            DeviceConnectivity.CHECKING -> "Checking device network capabilities…"
            DeviceConnectivity.ERROR -> errorMessage ?: "Unable to read network status on this device."
        }
}

/**
 * Pure mapping helper so unit tests can verify device-online vs backend-not-configured semantics
 * without Android framework mocks.
 */
object NetworkStatusMapper {
    fun fromCapabilities(
        hasActiveNetwork: Boolean,
        hasInternet: Boolean,
        isValidated: Boolean,
        transportLabel: String,
        checkedAtMs: Long,
        backendConfigured: Boolean = false
    ): NetworkStatusState {
        if (!hasActiveNetwork || !hasInternet) {
            return NetworkStatusState(
                connectivity = DeviceConnectivity.OFFLINE,
                transportLabel = "None",
                isValidatedInternet = false,
                backendStatus = if (backendConfigured) BackendReachability.OFFLINE else BackendReachability.NOT_CONFIGURED,
                lastCheckedMs = checkedAtMs
            )
        }
        return NetworkStatusState(
            connectivity = DeviceConnectivity.ONLINE,
            transportLabel = transportLabel,
            isValidatedInternet = isValidated,
            backendStatus = if (backendConfigured) BackendReachability.REACHABLE else BackendReachability.NOT_CONFIGURED,
            lastCheckedMs = checkedAtMs
        )
    }
}

/**
 * Lifecycle-safe ConnectivityManager monitor.
 * Call start() from DisposableEffect onStart / remember and stop() onDispose to avoid leaks.
 * Uses only normal install-time ACCESS_NETWORK_STATE permission.
 */
class NetworkMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val connectivityManager: ConnectivityManager? =
        runCatching { appContext.getSystemService(ConnectivityManager::class.java) }.getOrNull()

    private val _state = MutableStateFlow(NetworkStatusState())
    val state: StateFlow<NetworkStatusState> = _state.asStateFlow()

    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refresh()
        override fun onLost(network: Network) = refresh()
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) = refresh()
    }

    fun start() {
        refresh()
        val cm = connectivityManager ?: return
        if (registered) return
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            registered = true
        }.onFailure { err ->
            _state.value = NetworkStatusState(
                connectivity = DeviceConnectivity.ERROR,
                transportLabel = "Unavailable",
                backendStatus = BackendReachability.NOT_CONFIGURED,
                lastCheckedMs = System.currentTimeMillis(),
                errorMessage = err.message ?: "Network monitor registration failed."
            )
        }
    }

    fun stop() {
        val cm = connectivityManager ?: return
        if (!registered) return
        runCatching { cm.unregisterNetworkCallback(callback) }
        registered = false
    }

    fun refresh() {
        val now = System.currentTimeMillis()
        val cm = connectivityManager
        if (cm == null) {
            _state.value = NetworkStatusState(
                connectivity = DeviceConnectivity.ERROR,
                transportLabel = "Unavailable",
                backendStatus = BackendReachability.NOT_CONFIGURED,
                lastCheckedMs = now,
                errorMessage = "ConnectivityManager not available."
            )
            return
        }
        try {
            val network = cm.activeNetwork
            val caps = if (network != null) cm.getNetworkCapabilities(network) else null
            val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            val transport = when {
                caps == null -> "None"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Connected"
            }
            _state.value = NetworkStatusMapper.fromCapabilities(
                hasActiveNetwork = network != null,
                hasInternet = hasInternet,
                isValidated = isValidated,
                transportLabel = transport,
                checkedAtMs = now,
                backendConfigured = false
            )
        } catch (e: Exception) {
            _state.value = NetworkStatusState(
                connectivity = DeviceConnectivity.ERROR,
                transportLabel = "Error",
                backendStatus = BackendReachability.NOT_CONFIGURED,
                lastCheckedMs = now,
                errorMessage = e.message ?: "Failed to check network status."
            )
        }
    }
}
