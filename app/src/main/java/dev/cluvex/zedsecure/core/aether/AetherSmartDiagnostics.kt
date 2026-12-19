package dev.cluvex.zedsecure.core.aether

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.LinkProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetSocketAddress
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Privacy-conscious measurements for Aether Smart.
 *
 * Uses only the selected physical Network. It never reads public/private IP addresses,
 * SSID/BSSID, SIM identifiers, phone numbers, or precise location. TCP connect time is
 * explicitly not presented as ICMP ping. A failed probe is a reachability sample, not
 * proof of DPI or packet filtering.
 */
object AetherSmartDiagnostics {
    data class Snapshot(
        val networkType: String,
        val metered: Boolean,
        val validated: Boolean,
        val captivePortal: Boolean,
        val downstreamKbps: Int,
        val upstreamKbps: Int,
        val mtu: Int?,
        val dnsServerCount: Int,
        val routeCount: Int,
        val defaultRouteCount: Int,
        val ipv4Available: Boolean,
        val ipv6Available: Boolean,
        val dnsLatencyMs: Long?,
        val averageTcpConnectMs: Long?,
        val jitterMs: Long?,
        val packetLossPercent: Int?,
        val sampleCount: Int,
        val qualityScore: Int?,
        val measuredAtEpochMs: Long,
    ) {
        val hasMeasurements: Boolean get() = sampleCount > 0

        fun summaryFa(): String = buildString {
            append("شبکه=").append(networkType)
            append(" • دانلود تخمینی=").append(downstreamKbps).append("Kbps")
            append(" • آپلود تخمینی=").append(upstreamKbps).append("Kbps")
            append(" • DNS=").append(dnsLatencyMs?.let { "${it}ms" } ?: "نامشخص")
            append(" • TCP=").append(averageTcpConnectMs?.let { "${it}ms" } ?: "نامشخص")
            append(" • Jitter=").append(jitterMs?.let { "${it}ms" } ?: "نامشخص")
            append(" • Loss=").append(packetLossPercent?.let { "$it٪" } ?: "نامشخص")
            append(" • MTU=").append(mtu ?: "نامشخص")
            append(" • IPv4=").append(if (ipv4Available) "بله" else "خیر")
            append(" • IPv6=").append(if (ipv6Available) "بله" else "خیر")
            append(" • امتیاز تقریبی=").append(qualityScore?.let { "$it/100" } ?: "نامشخص")
        }
    }

    private data class TcpSample(val host: String, val latencyMs: Long?)

    /**
     * Samples DNS and two fixed TCP/443 destinations through the supplied physical network.
     * The short bounded test is intended for network changes, not continuous polling.
     */
    suspend fun measure(context: Context, network: Network?): Snapshot = withContext(Dispatchers.IO) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val selected = network ?: runCatching {
            cm?.allNetworks?.firstOrNull { candidate ->
                cm.getNetworkCapabilities(candidate)?.let {
                    it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                } == true
            }
        }.getOrNull()

        if (selected == null || cm == null) return@withContext emptySnapshot()

        val caps = cm.getNetworkCapabilities(selected)
        val links = cm.getLinkProperties(selected)
        val dnsStart = System.nanoTime()
        val dnsLatency = runCatching {
            selected.getAllByName("example.com").isNotEmpty()
        }.getOrDefault(false).let { ok ->
            if (ok) ((System.nanoTime() - dnsStart) / 1_000_000L).coerceAtLeast(1L) else null
        }

        val samples = buildList {
            listOf("1.1.1.1", "8.8.8.8").forEach { host ->
                repeat(2) { add(TcpSample(host, tcpConnect(selected, host, 443, 1_400))) }
            }
        }
        val successful = samples.mapNotNull { it.latencyMs }
        val failures = samples.size - successful.size
        val average = successful.takeIf { it.isNotEmpty() }?.average()?.roundToInt()?.toLong()
        // Compare repeat samples to the same endpoint; cross-endpoint latency differences
        // are not jitter and must not influence the quality decision.
        val jitterSamples = samples.groupBy { it.host }.values.flatMap { group ->
            group.mapNotNull { it.latencyMs }.zipWithNext { a, b -> abs(a - b) }
        }
        val jitter = jitterSamples.takeIf { it.isNotEmpty() }?.average()?.roundToInt()?.toLong()
        val loss = if (samples.isEmpty()) null else (failures * 100.0 / samples.size).roundToInt()
        val score = if (average == null || loss == null) null else {
            (100.0 - loss * 0.55 -
                (average / 20.0).coerceAtMost(25.0) -
                ((jitter ?: 0L) / 8.0).coerceAtMost(20.0))
                .roundToInt().coerceIn(0, 100)
        }

        Snapshot(
            networkType = networkType(caps),
            metered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            captivePortal = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true,
            downstreamKbps = caps?.linkDownstreamBandwidthKbps?.coerceAtLeast(0) ?: 0,
            upstreamKbps = caps?.linkUpstreamBandwidthKbps?.coerceAtLeast(0) ?: 0,
            mtu = links?.mtu?.takeIf { it > 0 },
            dnsServerCount = links?.dnsServers?.size ?: 0,
            routeCount = links?.routes?.size ?: 0,
            defaultRouteCount = links?.routes?.count { it.isDefaultRoute } ?: 0,
            ipv4Available = links?.linkAddresses?.any { it.address is Inet4Address } == true,
            ipv6Available = links?.linkAddresses?.any { it.address is Inet6Address } == true,
            dnsLatencyMs = dnsLatency,
            averageTcpConnectMs = average,
            jitterMs = jitter,
            packetLossPercent = loss,
            sampleCount = samples.size,
            qualityScore = score,
            measuredAtEpochMs = System.currentTimeMillis(),
        )
    }

    private fun tcpConnect(network: Network, host: String, port: Int, timeoutMs: Int): Long? =
        runCatching {
            network.socketFactory.createSocket().use { socket ->
                val started = System.nanoTime()
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(1L)
            }
        }.getOrNull()

    private fun networkType(caps: NetworkCapabilities?): String = when {
        caps == null -> "UNKNOWN"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "Other"
    }

    private fun emptySnapshot() = Snapshot(
        networkType = "OFFLINE",
        metered = true,
        validated = false,
        captivePortal = false,
        downstreamKbps = 0,
        upstreamKbps = 0,
        mtu = null,
        dnsServerCount = 0,
        routeCount = 0,
        defaultRouteCount = 0,
        ipv4Available = false,
        ipv6Available = false,
        dnsLatencyMs = null,
        averageTcpConnectMs = null,
        jitterMs = null,
        packetLossPercent = null,
        sampleCount = 0,
        qualityScore = null,
        measuredAtEpochMs = System.currentTimeMillis(),
    )
}
