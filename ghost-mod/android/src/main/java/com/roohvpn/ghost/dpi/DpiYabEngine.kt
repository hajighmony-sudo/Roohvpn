package com.roohvpn.ghost.dpi

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.math.sqrt

/**
 * Network diagnostics used by the independent DPI Finder settings page.
 *
 * These probes measure DNS resolution, TCP connect time, HTTPS reachability,
 * coarse link properties and device-wide traffic counters. They do not prove
 * DPI, identify a filtering mechanism, measure ICMP ping or IP packet loss.
 *
 * No carrier identity, cell identity, local IP, DNS-server address or location
 * permission is collected by this implementation.
 */
class DpiYabEngine(private val context: Context) {

    private val tag = "DpiYab"

    data class LatencySample(
        val host: String,
        val dnsResolveMs: Long? = null,
        val tcpConnectMs: Long? = null,
        val httpsResponseMs: Long? = null,
        val httpStatus: Int = -1,
        val ok: Boolean = false,
        val error: String? = null,
    )

    data class LatencySummary(
        val samples: List<LatencySample>,
        /** TCP connection time, not ICMP RTT. */
        val minMs: Long,
        val avgMs: Long,
        val maxMs: Long,
        /** Standard deviation across different test hosts, not packet jitter. */
        val latencyDispersionMs: Double,
        val failedProbeRate: Double,
    )

    data class NetworkSnapshot(
        val networkType: String,
        val linkDownstreamKbps: Int,
        val linkUpstreamKbps: Int,
        val validated: Boolean,
        val hasIpv4: Boolean,
        val hasIpv6: Boolean,
        val interfaceMtu: Int?,
    )

    data class TrafficSnapshot(
        /** Android device-wide counters; not per-app or per-VPN-core usage. */
        val mobileRx: Long,
        val mobileTx: Long,
        val totalRx: Long,
        val totalTx: Long,
    )

    data class DpiYabReport(
        /** A network-anomaly score only; it is not a DPI probability. */
        val networkAnomalyScore: Int,
        val networkCondition: String,
        /** No DPI-derived intensity recommendation is produced by these probes. */
        val suggestedGhostIntensity: Int?,
        val latency: LatencySummary,
        val network: NetworkSnapshot,
        val traffic: TrafficSnapshot,
        val anomalies: List<String>,
        val timestampMs: Long,
        val interpretationFa: String =
            "این گزارش کیفیت دسترسی شبکه را می‌سنجد؛ نوع یا شدت DPI از آن قابل اثبات نیست.",
    )

    private val probeHosts = listOf(
        "www.cloudflare.com",
        "www.microsoft.com",
        "www.digikala.com",
        "www.apple.com",
    )

    suspend fun runFullScan(): DpiYabReport = withContext(Dispatchers.IO) {
        val latency = measureLatency()
        val network = collectNetwork()
        val traffic = collectTraffic()
        val anomalies = buildList {
            if (latency.failedProbeRate > 0.35) add("https_or_tcp_probe_failures_high")
            if (latency.avgMs > 400) add("tcp_connect_latency_high")
            if (latency.latencyDispersionMs > 80) add("latency_spread_across_hosts_high")
            if (!network.validated) add("network_not_validated")
        }
        val score = scoreNetworkAnomalies(latency, network)
        val condition = when (score) {
            in 0..15 -> "stable"
            in 16..35 -> "variable"
            in 36..60 -> "degraded"
            else -> "poor"
        }

        Log.i(
            tag,
            "network diagnostics complete score=$score condition=$condition " +
                "failedRate=${latency.failedProbeRate} validated=${network.validated}",
        )

        DpiYabReport(
            networkAnomalyScore = score,
            networkCondition = condition,
            suggestedGhostIntensity = null,
            latency = latency,
            network = network,
            traffic = traffic,
            anomalies = anomalies,
            timestampMs = System.currentTimeMillis(),
        )
    }

    private fun scoreNetworkAnomalies(
        latency: LatencySummary,
        network: NetworkSnapshot,
    ): Int {
        var score = (latency.failedProbeRate * 45).toInt()
        score += when {
            latency.avgMs > 600 -> 25
            latency.avgMs > 350 -> 15
            latency.avgMs > 200 -> 8
            else -> 0
        }
        score += when {
            latency.latencyDispersionMs > 100 -> 15
            latency.latencyDispersionMs > 50 -> 8
            else -> 0
        }
        if (!network.validated) score += 15
        return score.coerceIn(0, 100)
    }

    private suspend fun measureLatency(): LatencySummary = coroutineScope {
        val samples = probeHosts.map { host -> async { probeOne(host) } }.map { it.await() }
        val successful = samples.mapNotNull { it.tcpConnectMs }
        val min = successful.minOrNull() ?: 0L
        val max = successful.maxOrNull() ?: 0L
        val avg = if (successful.isEmpty()) 0L else successful.average().toLong()
        val dispersion = if (successful.size < 2) 0.0 else {
            val mean = successful.average()
            sqrt(successful.map { (it - mean) * (it - mean) }.average())
        }
        val failed = samples.count { !it.ok }.toDouble() / samples.size.coerceAtLeast(1)
        LatencySummary(
            samples = samples,
            minMs = min,
            avgMs = avg,
            maxMs = max,
            latencyDispersionMs = dispersion,
            failedProbeRate = failed,
        )
    }

    private fun probeOne(host: String): LatencySample {
        val dnsStarted = System.nanoTime()
        val address = runCatching { InetAddress.getByName(host) }.getOrNull()
        val dnsMs = ((System.nanoTime() - dnsStarted) / 1_000_000L).coerceAtLeast(1L)
        if (address == null) {
            return LatencySample(host = host, dnsResolveMs = dnsMs, error = "DNS resolution failed")
        }

        val tcpStarted = System.nanoTime()
        val tcpMs = try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(address, 443), PROBE_TIMEOUT_MS)
            }
            ((System.nanoTime() - tcpStarted) / 1_000_000L).coerceAtLeast(1L)
        } catch (error: Exception) {
            return LatencySample(
                host = host,
                dnsResolveMs = dnsMs,
                error = error.javaClass.simpleName,
            )
        }

        var connection: HttpsURLConnection? = null
        return try {
            val httpsStarted = System.nanoTime()
            connection = URL("https://$host/").openConnection() as HttpsURLConnection
            connection.apply {
                connectTimeout = PROBE_TIMEOUT_MS
                readTimeout = PROBE_TIMEOUT_MS
                requestMethod = "HEAD"
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("User-Agent", "ROOHVPN-Network-Diagnostics")
            }
            val code = connection.responseCode
            val httpsMs = ((System.nanoTime() - httpsStarted) / 1_000_000L).coerceAtLeast(1L)

            LatencySample(
                host = host,
                dnsResolveMs = dnsMs,
                tcpConnectMs = tcpMs,
                httpsResponseMs = httpsMs,
                httpStatus = code,
                // Any HTTP response proves only that this HTTPS endpoint answered.
                ok = code in 100..599,
            )
        } catch (error: Exception) {
            LatencySample(
                host = host,
                dnsResolveMs = dnsMs,
                tcpConnectMs = tcpMs,
                error = error.javaClass.simpleName,
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun collectNetwork(): NetworkSnapshot {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = manager?.activeNetwork
        val capabilities = active?.let { manager.getNetworkCapabilities(it) }
        val links = active?.let { manager.getLinkProperties(it) }

        val type = when {
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "wifi"
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "cellular"
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "ethernet"
            else -> "other_or_offline"
        }

        return NetworkSnapshot(
            networkType = type,
            linkDownstreamKbps = capabilities?.linkDownstreamBandwidthKbps?.coerceAtLeast(0) ?: 0,
            linkUpstreamKbps = capabilities?.linkUpstreamBandwidthKbps?.coerceAtLeast(0) ?: 0,
            validated = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            hasIpv4 = links?.linkAddresses?.any { it.address is Inet4Address } == true,
            hasIpv6 = links?.linkAddresses?.any { it.address !is Inet4Address } == true,
            interfaceMtu = links?.mtu?.takeIf { it > 0 },
        )
    }

    private fun collectTraffic(): TrafficSnapshot = TrafficSnapshot(
        mobileRx = TrafficStats.getMobileRxBytes().coerceAtLeast(0L),
        mobileTx = TrafficStats.getMobileTxBytes().coerceAtLeast(0L),
        totalRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L),
        totalTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L),
    )

    private companion object {
        const val PROBE_TIMEOUT_MS = 4_000
    }
}
