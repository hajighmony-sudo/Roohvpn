package dev.cluvex.zedsecure.core.ghost

object GhostDnsHealth {
    data class ResolveSample(
        val host: String,
        val ok: Boolean,
        val latencyMs: Long,
        val addressCount: Int,
        val error: String? = null,
    )

    data class Report(
        val samples: List<ResolveSample>,
        val successRatePercent: Int,
        val averageLatencyMs: Long,
        val healthy: Boolean,
        val summaryFa: String,
    )

    private val hosts = listOf(
        "www.microsoft.com",
        "www.apple.com",
        "www.samsung.com",
        "www.hetzner.com",
        "www.digikala.com",
    )

    suspend fun check(): Report {
        val samples = hosts.map { host ->
            val r = ghostResolveHost(host)
            ResolveSample(host, r.ok, r.latencyMs, r.count, r.error)
        }
        val ok = samples.count { it.ok }
        val rate = if (samples.isEmpty()) 0 else ok * 100 / samples.size
        val avg = samples.filter { it.ok }.map { it.latencyMs }.let {
            if (it.isEmpty()) 0L else it.average().toLong()
        }
        val healthy = rate >= 60
        return Report(
            samples = samples,
            successRatePercent = rate,
            averageLatencyMs = avg,
            healthy = healthy,
            summaryFa = if (healthy) "DNS سالم ($rate٪ · ${avg} ms)" else "DNS ضعیف ($rate٪ · ${avg} ms)",
        )
    }
}
