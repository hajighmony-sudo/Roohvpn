package dev.cluvex.zedsecure.core.ghost

import dev.cluvex.zedsecure.platform.currentTimeMillis

/**
 * Reachability sampler, not a DPI classifier.
 *
 * HTTP HEAD success/failure and elapsed time cannot distinguish DPI from DNS,
 * routing, server, TLS, captive-portal or transient network failures. Therefore
 * this detector never labels SNI blocking, active probing or fingerprint rejection.
 */
class GhostDpiDetector(
    private val probeTargets: List<String> = DEFAULT_TARGETS,
    private val probe: suspend (String) -> GhostHttpSample = { host ->
        ghostHttpSample("https://$host/", "HEAD", PROBE_TIMEOUT_MS, 0)
    },
) {
    data class ProbeResult(
        val target: String,
        val success: Boolean,
        val latencyMs: Long,
        /** Reserved for a future packet-level detector; always false in HTTP-only mode. */
        val resetDetected: Boolean = false,
        /** Reserved for a future controlled SNI comparison; never inferred from latency. */
        val sniBlocked: Boolean = false,
        /** Reserved for a future controlled fingerprint comparison. */
        val fingerprintRejected: Boolean = false,
        val httpStatus: Int = -1,
        val error: String? = null,
    )

    data class DetectionResult(
        val level: DpiLevel,
        val types: List<DpiType>,
        val probes: List<ProbeResult>,
        val timestampMs: Long,
    ) {
        val successfulProbeCount: Int get() = probes.count { it.success }
        val failedProbeCount: Int get() = probes.count { !it.success }
    }

    suspend fun detect(): DetectionResult {
        val probes = probeTargets.map { host -> probeOne(host) }
        val types = if (probes.any { !it.success }) {
            listOf(DpiType.REACHABILITY_ANOMALY)
        } else {
            emptyList()
        }

        // Even when every endpoint responds, these probes do not establish that DPI is absent.
        return DetectionResult(
            level = DpiLevel.INCONCLUSIVE,
            types = types,
            probes = probes,
            timestampMs = currentTimeMillis(),
        )
    }

    private suspend fun probeOne(host: String): ProbeResult {
        val sample = runCatching { probe(host) }.getOrElse {
            GhostHttpSample(
                ok = false,
                code = -1,
                latencyMs = PROBE_TIMEOUT_MS.toLong(),
                bytesRead = 0,
                bodyMs = 0,
                error = it.message ?: it::class.simpleName,
            )
        }
        return ProbeResult(
            target = host,
            success = sample.ok,
            latencyMs = sample.latencyMs,
            // A plain HTTP result cannot prove any of these DPI mechanisms.
            resetDetected = false,
            sniBlocked = false,
            fingerprintRejected = false,
            httpStatus = sample.code,
            error = sample.error,
        )
    }

    companion object {
        private const val PROBE_TIMEOUT_MS = 3_500
        val DEFAULT_TARGETS = listOf(
            "www.microsoft.com",
            "www.apple.com",
            "www.nvidia.com",
            "www.samsung.com",
            "www.sony.com",
            "www.hetzner.com",
            "www.digitalocean.com",
        )
    }
}
