package com.example.data.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Centralized connectivity model distinguishing local network presence, cloud configuration
 * completeness, and backend reachability without blocking offline POS operation.
 */
sealed interface CloudConnectivityState {
    /** Device has no active internet-capable network. */
    data object Offline : CloudConnectivityState

    /** Device has internet connectivity, cloud configuration is complete, and backend is healthy. */
    data object InternetAvailable : CloudConnectivityState

    /** Device has internet and valid cloud config, but the cloud backend reported unavailability. */
    data class CloudServiceUnavailable(
        val reason: String,
        val checkedAtEpochMs: Long
    ) : CloudConnectivityState

    /** Cloud SDK configuration (e.g. google-services.json or firestore_database_id) is incomplete. */
    data class CloudConfigurationIncomplete(
        val missingComponents: List<String>
    ) : CloudConnectivityState
}

/**
 * Pure state-transition resolver enabling deterministic testing and clean separation between
 * device connectivity and backend availability.
 */
object CloudConnectivityStateResolver {
    fun resolve(
        hasInternet: Boolean,
        configStatus: CloudConfigStatus,
        backendUnavailableReason: String?,
        checkedAtEpochMs: Long = System.currentTimeMillis()
    ): CloudConnectivityState {
        if (!hasInternet) {
            return CloudConnectivityState.Offline
        }
        if (!configStatus.isComplete) {
            val missing = if (configStatus.isPotentialProdCrossTalkRisk) {
                configStatus.missingComponents + "dev_prod_project_isolation"
            } else {
                configStatus.missingComponents
            }
            return CloudConnectivityState.CloudConfigurationIncomplete(missingComponents = missing)
        }
        if (!backendUnavailableReason.isNullOrBlank()) {
            return CloudConnectivityState.CloudServiceUnavailable(
                reason = backendUnavailableReason,
                checkedAtEpochMs = checkedAtEpochMs
            )
        }
        return CloudConnectivityState.InternetAvailable
    }
}

/**
 * Event-driven ConnectivityManager observer.
 *
 * Cost-control design:
 * - Uses passive OS NetworkCallback events instead of background polling loops.
 * - Never executes unrequested cloud health pings on startup; backend availability transitions
 *   are updated passively via reportBackendUnavailable() / reportBackendReachable() when real
 *   cloud calls occur in later phases.
 */
class CloudConnectivityMonitor(
    context: Context,
    private val configStatusProvider: () -> CloudConfigStatus = {
        CloudEnvironmentResolver.inspectConfiguration(context.applicationContext)
    }
) {
    private val appContext = context.applicationContext
    private val connectivityManager: ConnectivityManager? =
        runCatching { appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
            .getOrNull()

    private val isRegistered = AtomicBoolean(false)

    @Volatile
    private var lastHasInternet: Boolean = queryCurrentInternetCapability()

    @Volatile
    private var lastBackendUnavailableReason: String? = null

    @Volatile
    private var lastBackendCheckEpochMs: Long = 0L

    private val _state = MutableStateFlow(computeCurrentState())
    val state: StateFlow<CloudConnectivityState> = _state.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            lastHasInternet = queryCurrentInternetCapability()
            refreshState()
        }

        override fun onLost(network: Network) {
            lastHasInternet = queryCurrentInternetCapability()
            refreshState()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            lastHasInternet = hasUsableInternet(networkCapabilities)
            refreshState()
        }

        override fun onUnavailable() {
            lastHasInternet = false
            refreshState()
        }
    }

    fun startMonitoring() {
        if (!isRegistered.compareAndSet(false, true)) {
            refreshState()
            return
        }
        val cm = connectivityManager
        if (cm == null) {
            lastHasInternet = false
            refreshState()
            return
        }
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, networkCallback)
        }.onFailure {
            isRegistered.set(false)
        }
        lastHasInternet = queryCurrentInternetCapability()
        refreshState()
    }

    fun stopMonitoring() {
        if (!isRegistered.compareAndSet(true, false)) return
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }
    }

    fun reportBackendUnavailable(reason: String, checkedAtEpochMs: Long = System.currentTimeMillis()) {
        lastBackendUnavailableReason = reason.ifBlank { "Cloud service unreachable" }
        lastBackendCheckEpochMs = checkedAtEpochMs
        refreshState()
    }

    fun reportBackendReachable(checkedAtEpochMs: Long = System.currentTimeMillis()) {
        lastBackendUnavailableReason = null
        lastBackendCheckEpochMs = checkedAtEpochMs
        refreshState()
    }

    fun refreshState() {
        _state.value = computeCurrentState()
    }

    private fun computeCurrentState(): CloudConnectivityState {
        return CloudConnectivityStateResolver.resolve(
            hasInternet = lastHasInternet,
            configStatus = configStatusProvider(),
            backendUnavailableReason = lastBackendUnavailableReason,
            checkedAtEpochMs = lastBackendCheckEpochMs
        )
    }

    private fun queryCurrentInternetCapability(): Boolean {
        val cm = connectivityManager ?: return false
        return runCatching {
            val activeNetwork = cm.activeNetwork ?: return@runCatching false
            val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching false
            hasUsableInternet(capabilities)
        }.getOrDefault(false)
    }

    private fun hasUsableInternet(capabilities: NetworkCapabilities): Boolean {
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return hasInternet && isValidated
    }
}
