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
import java.net.URL
import javax.net.ssl.HttpsURLConnection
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
        val ipv4Reachable: Boolean?,
        val ipv6Reachable: Boolean?,
        val dnsResolveDurationMs: Long?,
        val averageTcpConnectMs: Long?,
        val httpsResponseMs: Long?,
        val httpsReachable: Boolean?,
        val jitterMs: Long?,
        val tcpProbeFailurePercent: Int?,
        val sampleCount: Int,
        val qualityScore: Int?,
        val measuredAtEpochMs: Long,
        /** Wall time for this bounded probe sequence. */
        val measurementDurationMs: Long = 0L,
        /** Process CPU-time delta while the probes ran; not Aether-core-only CPU. */
        val processCpuTimeMs: Long? = null,
        /** Device-wide BatteryManager snapshots; these do not attribute energy to Aether. */
        val batteryCapacityPercent: Int? = null,
        val batteryChargeCounterUah: Int? = null,
        val batteryCurrentAverageUa: Int? = null,
        /** Previous device charge counter minus current counter, measured between snapshots. */
        val deviceChargeDeltaSincePreviousUah: Long? = null,
    ) {
        val hasMeasurements: Boolean get() = sampleCount > 0

        /** Difference between repeated TCP connect samples; not packet-level jitter. */
        val tcpConnectSpreadMs: Long? get() = jitterMs

        fun summaryFa(): String = buildString {
            append("شبکه=").append(networkType)
            append(" • دانلود تخمینی=").append(downstreamKbps).append("Kbps")
            append(" • آپلود تخمینی=").append(upstreamKbps).append("Kbps")
            append(" • DNS-resolve=").append(dnsResolveDurationMs?.let { "${it}ms" } ?: "نامشخص").append(" (ممکن است cache باشد)")
            append(" • TCP=").append(averageTcpConnectMs?.let { "${it}ms" } ?: "نامشخص")
            append(" • پراکندگی TCP-connect=").append(tcpConnectSpreadMs?.let { "${it}ms" } ?: "نامشخص")
            append(" • TCP probe fail=").append(tcpProbeFailurePercent?.let { "$it٪" } ?: "نامشخص")
            append(" • HTTPS/TLS=").append(httpsReachable?.let { if (it) "پاسخ معتبر" else "ناموفق" } ?: "نامشخص")
            append(" • HTTPS time=").append(httpsResponseMs?.let { "${it}ms" } ?: "نامشخص")
            append(" • MTU=").append(mtu ?: "نامشخص")
            append(" • IPv4=").append(if (ipv4Available) "بله" else "خیر")
            append(" • IPv6=").append(if (ipv6Available) "بله" else "خیر")
            append(" • IPv4 reachability=").append(ipv4Reachable?.let { if (it) "OK" else "ناموفق" } ?: "نامشخص")
            append(" • IPv6 reachability=").append(ipv6Reachable?.let { if (it) "OK" else "ناموفق" } ?: "نامشخص")
            append(" • امتیاز تقریبی=").append(qualityScore?.let { "$it/100" } ?: "نامشخص")
            append(" • زمان پروب=").append(measurementDurationMs).append("ms")
            append(" • CPU فرایند هنگام پروب=").append(processCpuTimeMs?.let { "${it}ms" } ?: "نامشخص")
            append(" • باتری دستگاه=").append(batteryCapacityPercent?.let { "$it٪" } ?: "نامشخص")
            append(" • شارژ شمارنده دستگاه=").append(batteryChargeCounterUah?.let { "${it}µAh" } ?: "نامشخص")
            append(" • جریان متوسط دستگاه=").append(batteryCurrentAverageUa?.let { "${it}µA" } ?: "نامشخص")
            append(" • تغییر شارژ از نمونه قبل=").append(deviceChargeDeltaSincePreviousUah?.let { "${it}µAh" } ?: "نامشخص")
            append(" (سنجه کل دستگاه؛ نه سهم اختصاصی Aether)")
        }
    }

    private data class TcpSample(val host: String, val latencyMs: Long?)

    private data class BatterySample(
        val capacityPercent: Int?,
        val chargeCounterUah: Int?,
        val currentAverageUa: Int?,
    )

    private fun batterySample(context: Context): BatterySample {
        val manager = runCatching {
            context.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
        }.getOrNull()
        fun read(property: Int): Int? = manager?.let {
            runCatching { it.getIntProperty(property) }.getOrNull()
                ?.takeUnless { value -> value == Int.MIN_VALUE }
        }
        return BatterySample(
            capacityPercent = read(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
                ?.takeIf { it in 0..100 },
            chargeCounterUah = read(android.os.BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                ?.takeIf { it > 0 },
            currentAverageUa = read(android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE),
        )
    }

    internal fun deviceChargeDeltaUah(previousUah: Int?, currentUah: Int?): Long? {
        if (previousUah == null || currentUah == null || previousUah <= 0 || currentUah <= 0) return null
        return previousUah.toLong() - currentUah.toLong()
    }

    /**
     * Samples DNS and two fixed TCP/443 destinations through the supplied physical network.
     * The short bounded test is intended for network changes, not continuous polling.
     */
    suspend fun measure(context: Context, network: Network?): Snapshot = withContext(Dispatchers.IO) {
        val wallStartedAtMs = android.os.SystemClock.elapsedRealtime()
        val cpuStartedAtMs = android.os.Process.getElapsedCpuTime()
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

        val ipv6Available = links?.linkAddresses?.any { it.address is Inet6Address } == true
        val https = httpsProbe(selected)
        val samples = buildList {
            listOf("1.1.1.1", "8.8.8.8").forEach { host ->
                repeat(2) { add(TcpSample(host, tcpConnect(selected, host, 443, 1_400))) }
            }
        }
        val successful = samples.mapNotNull { it.latencyMs }
        val ipv4Reachable = successful.isNotEmpty()
        val ipv6Reachable = if (ipv6Available) {
            listOf("2606:4700:4700::1111", "2001:4860:4860::8888")
                .any { host -> tcpConnect(selected, host, 443, 1_200) != null }
        } else {
            null
        }
        val failures = samples.size - successful.size
        val average = successful.takeIf { it.isNotEmpty() }?.average()?.roundToInt()?.toLong()
        // Compare repeat samples to the same endpoint; cross-endpoint latency differences
        // are not jitter and must not influence the quality decision.
        val tcpConnectSpreadSamples = samples.groupBy { it.host }.values.flatMap { group ->
            group.mapNotNull { it.latencyMs }.zipWithNext { a, b -> abs(a - b) }
        }
        val tcpConnectSpread = tcpConnectSpreadSamples.takeIf { it.isNotEmpty() }?.average()?.roundToInt()?.toLong()
        val probeFailure = if (samples.isEmpty()) null else (failures * 100.0 / samples.size).roundToInt()
        val score = if (average == null || probeFailure == null) null else {
            (100.0 - probeFailure * 0.55 -
                (average / 20.0).coerceAtMost(25.0) -
                ((tcpConnectSpread ?: 0L) / 8.0).coerceAtMost(20.0))
                .roundToInt().coerceIn(0, 100)
        }

        val battery = batterySample(context)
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
            ipv6Available = ipv6Available,
            ipv4Reachable = ipv4Reachable,
            ipv6Reachable = ipv6Reachable,
            dnsResolveDurationMs = dnsLatency,
            averageTcpConnectMs = average,
            httpsResponseMs = https?.first,
            httpsReachable = https?.second,
            jitterMs = tcpConnectSpread,
            tcpProbeFailurePercent = probeFailure,
            sampleCount = samples.size,
            qualityScore = score,
            measuredAtEpochMs = System.currentTimeMillis(),
            measurementDurationMs = (android.os.SystemClock.elapsedRealtime() - wallStartedAtMs).coerceAtLeast(0L),
            processCpuTimeMs = (android.os.Process.getElapsedCpuTime() - cpuStartedAtMs).coerceAtLeast(0L),
            batteryCapacityPercent = battery.capacityPercent,
            batteryChargeCounterUah = battery.chargeCounterUah,
            batteryCurrentAverageUa = battery.currentAverageUa,
        )
    }

    /**
     * A successful default-trust HTTPS response means TLS negotiation and certificate-chain
     * validation completed. A failure is only an HTTPS reachability failure, not proof of DPI.
     */
    private fun httpsProbe(network: Network): Pair<Long, Boolean>? =
        runCatching {
            val started = System.nanoTime()
            val connection = network.openConnection(URL("https://www.cloudflare.com/cdn-cgi/trace"))
                as HttpsURLConnection
            try {
                connection.requestMethod = "HEAD"
                connection.connectTimeout = 2_500
                connection.readTimeout = 2_500
                connection.instanceFollowRedirects = false
                val code = connection.responseCode
                val elapsed = ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(1L)
                elapsed to (code in 100..599)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()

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
        ipv4Reachable = null,
        ipv6Reachable = null,
        dnsResolveDurationMs = null,
        averageTcpConnectMs = null,
        httpsResponseMs = null,
        httpsReachable = null,
        jitterMs = null,
        tcpProbeFailurePercent = null,
        sampleCount = 0,
        qualityScore = null,
        measuredAtEpochMs = System.currentTimeMillis(),
    )
}
