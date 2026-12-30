package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NetworkTransport {
    WIFI,
    CELLULAR,
    ETHERNET,
    OFFLINE
}

data class NetworkStatus(
    val isOnline: Boolean = false,
    val isValidated: Boolean = false,
    val transport: NetworkTransport = NetworkTransport.OFFLINE,
    val lastChangedAt: Long = System.currentTimeMillis()
)

class NetworkMonitor(context: Context) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _status = MutableStateFlow(readCurrentStatus())
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _status.value = readCurrentStatus()
        }

        override fun onLost(network: Network) {
            _status.value = readCurrentStatus()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _status.value = mapCapabilities(networkCapabilities)
        }
    }

    fun start() {
        if (registered) return
        val cm = connectivityManager ?: return
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            registered = true
            _status.value = readCurrentStatus()
        } catch (_: Exception) {
            _status.value = readCurrentStatus()
        }
    }

    fun stop() {
        if (!registered) return
        try {
            connectivityManager?.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
            // Safe cleanup
        }
        registered = false
    }

    fun readCurrentStatus(): NetworkStatus {
        val cm = connectivityManager ?: return NetworkStatus()
        return try {
            val activeNetwork = cm.activeNetwork ?: return NetworkStatus()
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkStatus()
            mapCapabilities(caps)
        } catch (_: Exception) {
            NetworkStatus()
        }
    }

    private fun mapCapabilities(caps: NetworkCapabilities): NetworkStatus {
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransport.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransport.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransport.ETHERNET
            else -> NetworkTransport.OFFLINE
        }
        return NetworkStatus(
            isOnline = hasInternet && transport != NetworkTransport.OFFLINE,
            isValidated = hasInternet && isValidated,
            transport = if (hasInternet) transport else NetworkTransport.OFFLINE,
            lastChangedAt = System.currentTimeMillis()
        )
    }
}
