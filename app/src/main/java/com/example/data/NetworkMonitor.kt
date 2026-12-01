package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.model.NetworkConnectionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Observes live Wi-Fi and Mobile Data connectivity via ConnectivityManager.NetworkCallback
 * so weather data refreshes reliably across cellular and Wi-Fi transitions.
 */
class NetworkMonitor(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _connectionType = MutableStateFlow(readCurrentConnectionType())
    val connectionType: StateFlow<NetworkConnectionType> = _connectionType.asStateFlow()

    private var registered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _connectionType.value = readCurrentConnectionType()
        }

        override fun onLost(network: Network) {
            _connectionType.value = readCurrentConnectionType()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            _connectionType.value = readCurrentConnectionType()
        }
    }

    fun start() {
        if (registered || connectivityManager == null) return
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
            registered = true
            _connectionType.value = readCurrentConnectionType()
        } catch (_: Exception) {
            _connectionType.value = readCurrentConnectionType()
        }
    }

    fun stop() {
        if (!registered || connectivityManager == null) return
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        } finally {
            registered = false
        }
    }

    fun isOnline(): Boolean = readCurrentConnectionType() != NetworkConnectionType.OFFLINE

    private fun readCurrentConnectionType(): NetworkConnectionType {
        val cm = connectivityManager ?: return NetworkConnectionType.OFFLINE
        val activeNetwork = cm.activeNetwork ?: return NetworkConnectionType.OFFLINE
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkConnectionType.OFFLINE
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return NetworkConnectionType.OFFLINE

        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkConnectionType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkConnectionType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkConnectionType.OTHER
            else -> NetworkConnectionType.OTHER
        }
    }
}
