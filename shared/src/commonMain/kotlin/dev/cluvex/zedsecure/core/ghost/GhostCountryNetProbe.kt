package dev.cluvex.zedsecure.core.ghost

import dev.cluvex.zedsecure.platform.currentTimeMillis

object GhostCountryNetProbe {
    data class CountryEndpoint(
        val countryCode: String,
        val countryFa: String,
        val countryEn: String,
        val host: String,
    )

    data class CountrySample(
        val countryCode: String,
        val countryFa: String,
        val countryEn: String,
        val host: String,
        val reachable: Boolean,
        val latencyMs: Long,
        val downloadKbps: Double,
        val httpCode: Int,
        val error: String? = null,
    )

    data class CountryReport(
        val samples: List<CountrySample>,
        val bestCountryCode: String?,
        val bestLatencyMs: Long?,
        val averageLatencyMs: Long,
        val reachableCount: Int,
        val timestampMs: Long,
        val iranTime: String,
        val summaryFa: String,
    )

    val catalog: List<CountryEndpoint> = listOf(
        CountryEndpoint("DE", "آلمان", "Germany", "www.hetzner.com"),
        CountryEndpoint("NL", "هلند", "Netherlands", "www.digitalocean.com"),
        CountryEndpoint("GB", "بریتانیا", "United Kingdom", "www.bbc.co.uk"),
        CountryEndpoint("FR", "فرانسه", "France", "www.ovh.com"),
        CountryEndpoint("FI", "فنلاند", "Finland", "www.nokia.com"),
        CountryEndpoint("US", "آمریکا", "United States", "www.microsoft.com"),
        CountryEndpoint("US", "آمریکا (غربی)", "United States West", "www.apple.com"),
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

    suspend fun probe(countryCodes: List<String> = emptyList(), timeoutMs: Int = 4000): CountryReport {
        val wanted = countryCodes.map { it.uppercase() }.toSet()
        val targets = if (wanted.isEmpty()) catalog else catalog.filter { it.countryCode in wanted }
        val samples = targets.map { sampleOne(it, timeoutMs) }
        val reachable = samples.filter { it.reachable }
        val best = reachable.minByOrNull { it.latencyMs }
        val avg = if (reachable.isEmpty()) 0L else reachable.map { it.latencyMs }.average().toLong()
        val now = currentTimeMillis()
        val summary = buildString {
            append("کشورهای قابل‌دسترس: ")
            append(reachable.size)
            append("/")
            append(samples.size)
            if (best != null) {
                append(" · بهترین: ")
                append(best.countryFa)
                append(" (")
                append(best.latencyMs)
                append(" ms")
                if (best.downloadKbps > 0) {
                    append(", ~")
                    append(best.downloadKbps.toLong())
                    append(" kbps")
                }
                append(")")
            }
            append(" · میانگین: ")
            append(avg)
            append(" ms")
        }
        return CountryReport(
            samples = samples.sortedBy { if (it.reachable) it.latencyMs else Long.MAX_VALUE },
            bestCountryCode = best?.countryCode,
            bestLatencyMs = best?.latencyMs,
            averageLatencyMs = avg,
            reachableCount = reachable.size,
            timestampMs = now,
            iranTime = formatIranTime(now),
            summaryFa = summary,
        )
    }

    private suspend fun sampleOne(ep: CountryEndpoint, timeoutMs: Int): CountrySample {
        val sample = ghostHttpSample("https://${ep.host}/", "GET", timeoutMs, 64 * 1024)
        val kbps = if (sample.bytesRead > 0 && sample.bodyMs > 0) {
            (sample.bytesRead * 8.0 / 1000.0) / (sample.bodyMs / 1000.0)
        } else 0.0
        return CountrySample(
            countryCode = ep.countryCode,
            countryFa = ep.countryFa,
            countryEn = ep.countryEn,
            host = ep.host,
            reachable = sample.ok,
            latencyMs = sample.latencyMs,
            downloadKbps = kbps,
            httpCode = sample.code,
            error = sample.error,
        )
    }
}
