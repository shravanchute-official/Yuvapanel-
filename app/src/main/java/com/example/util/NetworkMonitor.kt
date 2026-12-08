package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

enum class NetworkStatus {
    AVAILABLE,      // Good internet
    SLOW,           // Slow internet or high latency
    UNAVAILABLE     // No internet connection
}

class NetworkMonitor(private val context: Context) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun currentStatus(): NetworkStatus {
        val cm = connectivityManager ?: return NetworkStatus.UNAVAILABLE
        val activeNetwork = cm.activeNetwork ?: return NetworkStatus.UNAVAILABLE
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkStatus.UNAVAILABLE

        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return NetworkStatus.UNAVAILABLE

        val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val downstreamKbps = capabilities.linkDownstreamBandwidthKbps

        // If downstream bandwidth is reported below 350 Kbps or unvalidated
        if (!isValidated || (downstreamKbps in 1..350)) {
            return NetworkStatus.SLOW
        }

        return NetworkStatus.AVAILABLE
    }

    val networkStatusFlow: Flow<NetworkStatus> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentStatus())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                if (!hasInternet) {
                    trySend(NetworkStatus.UNAVAILABLE)
                    return
                }

                val isValidated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                val downstreamKbps = networkCapabilities.linkDownstreamBandwidthKbps

                val status = if (!isValidated || (downstreamKbps in 1..350)) {
                    NetworkStatus.SLOW
                } else {
                    NetworkStatus.AVAILABLE
                }
                trySend(status)
            }

            override fun onLost(network: Network) {
                trySend(NetworkStatus.UNAVAILABLE)
            }

            override fun onUnavailable() {
                trySend(NetworkStatus.UNAVAILABLE)
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        try {
            connectivityManager?.registerNetworkCallback(request, callback)
        } catch (e: Exception) {
            trySend(currentStatus())
        }

        // Emit initial value immediately
        trySend(currentStatus())

        awaitClose {
            try {
                connectivityManager?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {}
        }
    }.distinctUntilChanged()
}
