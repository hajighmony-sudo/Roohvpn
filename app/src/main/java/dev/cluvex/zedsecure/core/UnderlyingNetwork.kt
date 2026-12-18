package dev.cluvex.zedsecure.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.HandlerThread

object UnderlyingNetwork {
    private val handler by lazy { Handler(HandlerThread("zed-networks").apply { start() }.looper) }

    private val request: NetworkRequest
        get() = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()

    fun watch(context: Context, callback: ConnectivityManager.NetworkCallback): Result<Unit> = runCatching {
        val cm = checkNotNull(context.getSystemService(ConnectivityManager::class.java)) { "no connectivity service" }
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                cm.registerBestMatchingNetworkCallback(request, callback, handler)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                cm.registerNetworkCallback(request, callback, handler)
            else ->
                cm.registerNetworkCallback(request, callback)
        }
    }

    /**
     * Return the best currently available physical Internet network.
     *
     * Older Android versions cannot expose the best underlying network while a VPN is the
     * default route. In that case we rank only NOT_VPN networks, preferring validated links,
     * then Ethernet/Wi-Fi/cellular, then unmetered and higher estimated bandwidth.
     */
    fun bestAvailable(context: Context): Pair<android.net.Network, NetworkCapabilities>? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        return runCatching {
            cm.allNetworks.asSequence()
                .mapNotNull { network ->
                    cm.getNetworkCapabilities(network)?.let { network to it }
                }
                .filter { (_, capabilities) ->
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                }
                .maxByOrNull { (_, capabilities) -> score(capabilities) }
        }.getOrNull()
    }

    private fun score(capabilities: NetworkCapabilities): Long {
        val transport = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> 30_000_000L
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> 20_000_000L
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> 10_000_000L
            else -> 0L
        }
        val quality = (
            capabilities.linkDownstreamBandwidthKbps.coerceAtLeast(0).toLong() +
                capabilities.linkUpstreamBandwidthKbps.coerceAtLeast(0).toLong()
            ).coerceAtMost(5_000_000L)
        return (if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) 1_000_000_000L else 0L) +
            (if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)) 5_000_000L else 0L) +
            transport +
            (if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) 2_000_000L else 0L) +
            quality
    }

    fun unwatch(context: Context, callback: ConnectivityManager.NetworkCallback) {
        runCatching { context.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(callback) }
    }
}
