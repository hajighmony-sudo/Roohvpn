package com.roohvpn.ghost.dpi

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.math.max
import kotlin.math.sqrt

/**
 * DPI یاب — جمع‌آوری heuristic بدون روت.
 * خروجی برای UI کاشی DPI یاب و پیشنهاد شدت GHOST.
 */
class DpiYabEngine(private val context: Context) {

    private val tag = "DpiYab"

    data class LatencySample(
        val host: String,
        val rttMs: Long? = null,
        val tcpConnectMs: Long? = null,
        val tlsMs: Long? = null,
        val dnsMs: Long? = null,
        val ttfbMs: Long? = null,
        val ok: Boolean = false,
        val error: String? = null,
    )

    data class LatencySummary(
        val samples: List<LatencySample>,
        val minMs: Long,
        val avgMs: Long,
        val maxMs: Long,
        val jitterMs: Double,
        val timeoutRate: Double,
    )

    data class IpOperatorInfo(
        val networkType: String,
        val roaming: Boolean,
        val mcc: String?,
        val mnc: String?,
        val operatorName: String?,
        val privateAddresses: List<String>,
        val linkDownstreamKbps: Int,
        val linkUpstreamKbps: Int,
        val validated: Boolean,
        val hasIpv4: Boolean,
        val hasIpv6: Boolean,
        val dnsServers: List<String>,
        val interfaceMtu: Int?,
    )

    data class RadioSnapshot(
        val available: Boolean,
        val notes: String,
        val metrics: Map<String, String>,
    )

    data class TrafficSnapshot(
        val mobileRx: Long,
        val mobileTx: Long,
        val totalRx: Long,
        val totalTx: Long,
    )

    data class DpiYabReport(
        val dpiScore: Int,
        val dpiLevel: String,
        val suggestedGhostIntensity: Int,
        val latency: LatencySummary,
        val ipOperator: IpOperatorInfo,
        val radio: RadioSnapshot,
        val traffic: TrafficSnapshot,
        val anomalies: List<String>,
        val timestampMs: Long,
    )

    private val probeHosts = listOf(
        "www.cloudflare.com",
        "www.microsoft.com",
        "www.digikala.com",
        "1.1.1.1",
    )

    suspend fun runFullScan(): DpiYabReport = withContext(Dispatchers.IO) {
        val latency = measureLatency()
        val ip = collectIpOperator()
        val radio = collectRadio()
        val traffic = collectTraffic()
        val anomalies = mutableListOf<String>()

        if (latency.timeoutRate > 0.35) anomalies += "timeout_rate_high"
        if (latency.jitterMs > 40) anomalies += "jitter_high"
        if (latency.avgMs > 400) anomalies += "latency_high"
        if (ip.linkDownstreamKbps in 1..1500 && radio.available) {
            val rsrp = radio.metrics["rsrp"]?.toIntOrNull()
            if (rsrp != null && rsrp > -95) anomalies += "throttle_suspect_good_radio_low_bw"
        }
        if (!ip.hasIpv6) anomalies += "ipv6_absent"

        val score = scoreDpi(latency, anomalies)
        val level = when (score) {
            in 0..15 -> "none"
            in 16..35 -> "low"
            in 36..60 -> "medium"
            in 61..80 -> "high"
            else -> "extreme"
        }
        val suggested = when (level) {
            "none" -> 25
            "low" -> 40
            "medium" -> 55
            "high" -> 75
            else -> 90
        }

        Log.i(tag, "scan done score=$score level=$level suggested=$suggested anomalies=$anomalies")
        DpiYabReport(
            dpiScore = score,
            dpiLevel = level,
            suggestedGhostIntensity = suggested,
            latency = latency,
            ipOperator = ip,
            radio = radio,
            traffic = traffic,
            anomalies = anomalies,
            timestampMs = System.currentTimeMillis(),
        )
    }

    private fun scoreDpi(latency: LatencySummary, anomalies: List<String>): Int {
        var s = 0
        s += (latency.timeoutRate * 40).toInt()
        s += when {
            latency.avgMs > 600 -> 25
            latency.avgMs > 350 -> 15
            latency.avgMs > 200 -> 8
            else -> 0
        }
        s += when {
            latency.jitterMs > 60 -> 15
            latency.jitterMs > 30 -> 8
            else -> 0
        }
        s += anomalies.size * 6
        return s.coerceIn(0, 100)
    }

    private suspend fun measureLatency(): LatencySummary = coroutineScope {
        val samples = probeHosts.map { host -> async { probeOne(host) } }.map { it.await() }
        val okRtts = samples.mapNotNull { it.rttMs ?: it.tcpConnectMs }
        val min = okRtts.minOrNull() ?: 0L
        val max = okRtts.maxOrNull() ?: 0L
        val avg = if (okRtts.isEmpty()) 0L else okRtts.average().toLong()
        val jitter = if (okRtts.size < 2) 0.0 else {
            val mean = okRtts.average()
            sqrt(okRtts.map { (it - mean) * (it - mean) }.average())
        }
        val timeouts = samples.count { !it.ok }.toDouble() / samples.size.coerceAtLeast(1)
        LatencySummary(samples, min, avg, max, jitter, timeouts)
    }

    private fun probeOne(host: String): LatencySample {
        val dnsT0 = System.nanoTime()
        val addr = runCatching { InetAddress.getByName(host) }.getOrNull()
        val dnsMs = (System.nanoTime() - dnsT0) / 1_000_000
        if (addr == null) return LatencySample(host, dnsMs = dnsMs, error = "dns")

        val t0 = System.nanoTime()
        return try {
            Socket().use { sock ->
                sock.soTimeout = 4000
                sock.connect(InetSocketAddress(addr, 443), 4000)
                val tcpMs = (System.nanoTime() - t0) / 1_000_000
                // lightweight TLS+TTFB via HTTPS HEAD/GET small
                val tlsT0 = System.nanoTime()
                val conn = (URL("https://$host/").openConnection() as HttpsURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    requestMethod = "HEAD"
                    instanceFollowRedirects = false
                }
                conn.connect()
                val code = conn.responseCode
                val tlsMs = (System.nanoTime() - tlsT0) / 1_000_000
                conn.disconnect()
                LatencySample(
                    host = host,
                    rttMs = tcpMs,
                    tcpConnectMs = tcpMs,
                    tlsMs = tlsMs,
                    dnsMs = dnsMs,
                    ttfbMs = tlsMs,
                    ok = code in 200..499,
                )
            }
        } catch (t: Throwable) {
            LatencySample(host, dnsMs = dnsMs, ok = false, error = t.javaClass.simpleName)
        }
    }

    private fun collectIpOperator(): IpOperatorInfo {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val net = cm.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        val lp = net?.let { cm.getLinkProperties(it) }

        val type = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "cellular"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "wifi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "ethernet"
            else -> "other"
        }
        val addrs = lp?.linkAddresses?.map { it.address.hostAddress ?: it.address.toString() }.orEmpty()
        val dns = lp?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()
        val op = tm?.networkOperator?.padStart(5, '0')
        val mcc = op?.take(3)
        val mnc = op?.drop(3)

        return IpOperatorInfo(
            networkType = type,
            roaming = tm?.isNetworkRoaming == true,
            mcc = mcc,
            mnc = mnc,
            operatorName = tm?.networkOperatorName,
            privateAddresses = addrs,
            linkDownstreamKbps = caps?.linkDownstreamBandwidthKbps ?: 0,
            linkUpstreamKbps = caps?.linkUpstreamBandwidthKbps ?: 0,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            hasIpv4 = addrs.any { it.contains('.') && !it.contains(':') },
            hasIpv6 = addrs.any { it.contains(':') },
            dnsServers = dns,
            interfaceMtu = lp?.mtu,
        )
    }

    private fun collectRadio(): RadioSnapshot {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return RadioSnapshot(false, "location permission required for CellInfo", emptyMap())
        }
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return RadioSnapshot(false, "no telephony", emptyMap())
        val metrics = linkedMapOf<String, String>()
        return try {
            val infos = tm.allCellInfo ?: emptyList()
            for (info in infos) {
                when (info) {
                    is CellInfoLte -> {
                        val s = info.cellSignalStrength
                        metrics["rsrp"] = s.rsrp.toString()
                        metrics["rsrq"] = s.rsrq.toString()
                        metrics["rssi"] = if (Build.VERSION.SDK_INT >= 29) s.rssi.toString() else ""
                        metrics["rssnr"] = s.rssnr.toString()
                        metrics["pci"] = info.cellIdentity.pci.toString()
                        metrics["earfcn"] = info.cellIdentity.earfcn.toString()
                        metrics["tac"] = info.cellIdentity.tac.toString()
                    }
                    else -> {
                        if (Build.VERSION.SDK_INT >= 29 && info is CellInfoNr) {
                            val ss = info.cellSignalStrength
                            metrics["ss_rsrp"] = ss.dbm.toString()
                            // NR fields vary by API; keep best-effort
                        }
                    }
                }
            }
            RadioSnapshot(metrics.isNotEmpty(), if (metrics.isEmpty()) "no cell info" else "ok", metrics)
        } catch (t: Throwable) {
            RadioSnapshot(false, t.message ?: "radio error", emptyMap())
        }
    }

    private fun collectTraffic(): TrafficSnapshot {
        return TrafficSnapshot(
            mobileRx = max(0L, TrafficStats.getMobileRxBytes()),
            mobileTx = max(0L, TrafficStats.getMobileTxBytes()),
            totalRx = max(0L, TrafficStats.getTotalRxBytes()),
            totalTx = max(0L, TrafficStats.getTotalTxBytes()),
        )
    }
}
