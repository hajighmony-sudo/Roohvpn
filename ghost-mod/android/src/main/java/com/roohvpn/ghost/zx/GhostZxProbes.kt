package com.roohvpn.ghost.zx

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun ghostZxIranTime(epochMs: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("Asia/Tehran") }
        .format(Date(epochMs)) + " (به وقت ایران)"

/**
 * تشخیص تقریبی DPI با پروب HTTPS موازی. این heuristic است نه اثبات:
 * اگر خود سایت‌های پروب فیلتر باشند، نتیجه «DPI بیشتر» می‌شود.
 */
class GhostZxDpiDetector {
    data class ProbeResult(
        val target: String, val success: Boolean, val latencyMs: Long,
        val resetDetected: Boolean, val sniBlocked: Boolean, val fingerprintRejected: Boolean,
    )

    data class DetectionResult(
        val level: DpiLevel, val types: List<DpiType>,
        val probes: List<ProbeResult>, val timestampMs: Long,
    )

    private val probeTargets = listOf(
        "www.microsoft.com", "www.apple.com", "www.nvidia.com", "www.samsung.com",
        "www.sony.com", "www.hetzner.com", "www.digitalocean.com",
    )

    suspend fun detect(): DetectionResult = withContext(Dispatchers.IO) {
        val probes = coroutineScope { probeTargets.map { async { probeOne(it) } }.awaitAll() }
        val failed = probes.count { !it.success || it.resetDetected || it.sniBlocked || it.fingerprintRejected }
        val level = when {
            failed == 0 -> DpiLevel.NONE
            failed <= 2 -> DpiLevel.LOW
            failed <= 3 -> DpiLevel.MEDIUM
            failed <= 5 -> DpiLevel.HIGH
            else -> DpiLevel.EXTREME
        }
        val types = mutableListOf<DpiType>()
        if (probes.any { it.sniBlocked }) types += DpiType.SNI_BLOCKING
        if (probes.any { it.fingerprintRejected }) types += DpiType.TLS_FINGERPRINT
        if (probes.any { it.resetDetected }) types += DpiType.ACTIVE_PROBING
        if (probes.count { !it.success } >= 4) types += DpiType.PROTOCOL_SIGNATURE
        DetectionResult(
            level, types.ifEmpty { if (failed > 0) listOf(DpiType.UNKNOWN) else emptyList() },
            probes, System.currentTimeMillis(),
        )
    }

    private fun probeOne(host: String): ProbeResult = try {
        val t0 = System.nanoTime()
        val conn = (URL("https://$host/").openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"; connectTimeout = 3500; readTimeout = 3500
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "RoohVPN-GhostZxDetector/1.0")
        }
        val code = conn.responseCode
        val latency = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        conn.disconnect()
        ProbeResult(host, code in 100..599, latency, false, false, false)
    } catch (t: Throwable) {
        val msg = (t.message ?: "").lowercase()
        val reset = "reset" in msg || "broken pipe" in msg || "eof" in msg
        val timeout = t is java.net.SocketTimeoutException || "timed out" in msg
        ProbeResult(host, false, 3500, reset, timeout && !reset, false)
    }
}

object GhostZxDnsHealth {
    data class ResolveSample(val host: String, val ok: Boolean, val latencyMs: Long, val addressCount: Int, val error: String? = null)
    data class Report(val samples: List<ResolveSample>, val successRatePercent: Int, val averageLatencyMs: Long, val healthy: Boolean, val summaryFa: String)

    private val hosts = listOf("www.microsoft.com", "www.apple.com", "www.samsung.com", "www.hetzner.com", "www.digikala.com")

    suspend fun check(): Report = withContext(Dispatchers.IO) {
        val samples = coroutineScope { hosts.map { h -> async { resolveOne(h) } }.awaitAll() }
        val rate = if (samples.isEmpty()) 0 else samples.count { it.ok } * 100 / samples.size
        val avg = samples.filter { it.ok }.map { it.latencyMs }.let { if (it.isEmpty()) 0L else it.average().toLong() }
        val healthy = rate >= 60
        Report(samples, rate, avg, healthy, if (healthy) "DNS سالم ($rate٪ • میانگین $avg ms)" else "DNS ضعیف ($rate٪ • میانگین $avg ms)")
    }

    private fun resolveOne(host: String): ResolveSample = try {
        val t0 = System.nanoTime()
        val a = InetAddress.getAllByName(host)
        ResolveSample(host, a.isNotEmpty(), ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L), a.size)
    } catch (t: Throwable) {
        ResolveSample(host, false, 0L, 0, t.message ?: t::class.simpleName)
    }
}

object GhostZxCountryProbe {
    data class CountryEndpoint(val countryCode: String, val countryFa: String, val countryEn: String, val host: String, val path: String = "/")
    data class CountrySample(
        val countryCode: String, val countryFa: String, val countryEn: String, val host: String,
        val reachable: Boolean, val latencyMs: Long, val downloadKbps: Double, val httpCode: Int, val error: String? = null,
    )
    data class CountryReport(
        val samples: List<CountrySample>, val bestCountryCode: String?, val bestLatencyMs: Long?,
        val averageLatencyMs: Long, val reachableCount: Int, val timestampMs: Long, val iranTime: String, val summaryFa: String,
    )

    val catalog: List<CountryEndpoint> = listOf(
        CountryEndpoint("DE", "آلمان", "Germany", "www.hetzner.com"),
        CountryEndpoint("NL", "هلند", "Netherlands", "www.digitalocean.com"),
        CountryEndpoint("GB", "بریتانیا", "United Kingdom", "www.bbc.co.uk"),
        CountryEndpoint("FR", "فرانسه", "France", "www.ovh.com"),
        CountryEndpoint("FI", "فنلاند", "Finland", "www.nokia.com"),
        CountryEndpoint("US", "آمریکا", "United States", "www.microsoft.com"),
        CountryEndpoint("CA", "کانادا", "Canada", "www.shopify.com"),
        CountryEndpoint("TR", "ترکیه", "Turkey", "www.trendyol.com"),
        CountryEndpoint("AE", "امارات", "UAE", "www.etisalat.ae"),
        CountryEndpoint("SG", "سنگاپور", "Singapore", "www.singaporeair.com"),
        CountryEndpoint("JP", "ژاپن", "Japan", "www.sony.com"),
        CountryEndpoint("KR", "کره جنوبی", "South Korea", "www.samsung.com"),
        CountryEndpoint("IN", "هند", "India", "www.flipkart.com"),
        CountryEndpoint("RU", "روسیه", "Russia", "www.yandex.ru"),
        CountryEndpoint("CN", "چین", "China", "www.baidu.com"),
        CountryEndpoint("BR", "برزیل", "Brazil", "www.uol.com.br"),
        CountryEndpoint("IR", "ایران", "Iran", "www.digikala.com"),
    )

    suspend fun probe(countryCodes: List<String> = emptyList(), timeoutMs: Int = 4000, sampleBytes: Int = 64 * 1024): CountryReport =
        withContext(Dispatchers.IO) {
            val wanted = countryCodes.map { it.uppercase() }
            val targets = if (wanted.isEmpty()) catalog else catalog.filter { it.countryCode in wanted }
            val samples = coroutineScope { targets.map { ep -> async { sampleOne(ep, timeoutMs, sampleBytes) } }.awaitAll() }
            val reachable = samples.filter { it.reachable }
            val best = reachable.minByOrNull { it.latencyMs }
            val avg = if (reachable.isEmpty()) 0L else reachable.map { it.latencyMs }.average().toLong()
            val now = System.currentTimeMillis()
            val summary = buildString {
                append("کشورهای قابل‌دسترس: ").append(reachable.size).append("/").append(samples.size)
                if (best != null) append(" • بهترین: ").append(best.countryFa).append(" (").append(best.latencyMs).append(" ms)")
                append(" • میانگین تأخیر: ").append(avg).append(" ms")
            }
            CountryReport(
                samples.sortedBy { if (it.reachable) it.latencyMs else Long.MAX_VALUE },
                best?.countryCode, best?.latencyMs, avg, reachable.size, now, ghostZxIranTime(now), summary,
            )
        }

    private fun sampleOne(ep: CountryEndpoint, timeoutMs: Int, sampleBytes: Int): CountrySample = try {
        val t0 = System.nanoTime()
        val conn = (URL("https://${ep.host}${ep.path}").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = timeoutMs; readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "RoohVPN-GhostZxCountryProbe/1.0")
        }
        val code = conn.responseCode
        val latency = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        var kbps = 0.0
        if (code in 200..399) {
            try {
                val stream = conn.inputStream
                val buf = ByteArray(minOf(sampleBytes, 32 * 1024))
                val t1 = System.nanoTime()
                var total = 0
                while (total < sampleBytes) {
                    val n = stream.read(buf)
                    if (n <= 0) break
                    total += n
                }
                val sec = ((System.nanoTime() - t1) / 1_000_000_000.0).coerceAtLeast(0.001)
                if (total > 0) kbps = (total * 8.0 / 1000.0) / sec
                stream.close()
            } catch (_: Throwable) {
            }
        }
        conn.disconnect()
        CountrySample(ep.countryCode, ep.countryFa, ep.countryEn, ep.host, code in 200..399, latency, kbps, code)
    } catch (t: Throwable) {
        CountrySample(ep.countryCode, ep.countryFa, ep.countryEn, ep.host, false, timeoutMs.toLong(), 0.0, -1, t.message ?: t::class.simpleName)
    }
}

object GhostZxExitAdvisor {
    data class Advice(val preferredCountryCodes: List<String>, val avoidCountryCodes: List<String>, val scoreByCountry: Map<String, Double>, val reasonFa: String)

    fun advise(report: GhostZxCountryProbe.CountryReport): Advice {
        val scores = mutableMapOf<String, Double>()
        val avoid = mutableListOf<String>()
        report.samples.groupBy { it.countryCode }.forEach { (code, list) ->
            val best = list.filter { it.reachable }.minByOrNull { it.latencyMs }
            if (best == null) { avoid += code; scores[code] = 0.0 } else {
                scores[code] = (1000.0 / (best.latencyMs + 1)).coerceAtMost(50.0) + (best.downloadKbps / 100.0).coerceAtMost(40.0) + 10.0
            }
        }
        val preferred = scores.entries.filter { it.value > 0 }.sortedByDescending { it.value }.map { it.key }.distinct().take(5)
        val reason = if (preferred.isEmpty()) "هیچ مسیر سالمی از اسکن کشور پیدا نشد"
        else "پیشنهاد خروج: " + preferred.joinToString("، ") + (report.bestCountryCode?.let { " • بهترین تأخیر: $it" } ?: "")
        return Advice(preferred, avoid.distinct(), scores, reason)
    }
}
