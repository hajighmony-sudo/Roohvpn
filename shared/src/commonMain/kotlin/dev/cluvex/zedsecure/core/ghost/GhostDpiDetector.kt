package dev.cluvex.zedsecure.core.ghost

import dev.cluvex.zedsecure.platform.currentTimeMillis

class GhostDpiDetector {
    data class ProbeResult(
        val target: String,
        val success: Boolean,
        val latencyMs: Long,
        val resetDetected: Boolean,
        val sniBlocked: Boolean,
        val fingerprintRejected: Boolean,
    )

    data class DetectionResult(
        val level: DpiLevel,
        val types: List<DpiType>,
        val probes: List<ProbeResult>,
        val timestampMs: Long,
    )

    private val probeTargets = listOf(
        "www.microsoft.com",
        "www.apple.com",
        "www.nvidia.com",
        "www.samsung.com",
        "www.sony.com",
        "www.hetzner.com",
        "www.digitalocean.com",
    )

    suspend fun detect(): DetectionResult {
        val probes = probeTargets.map { probeOne(it) }
        val failed = probes.count { !it.success || it.resetDetected || it.sniBlocked || it.fingerprintRejected }
        val level = when {
            failed == 0 -> DpiLevel.NONE
            failed <= 2 -> DpiLevel.LOW
            failed <= 3 -> DpiLevel.MEDIUM
            failed <= 5 -> DpiLevel.HIGH
            else -> DpiLevel.EXTREME
        }
        val types = buildList {
            if (probes.any { it.sniBlocked }) add(DpiType.SNI_BLOCKING)
            if (probes.any { it.fingerprintRejected }) add(DpiType.TLS_FINGERPRINT)
            if (probes.any { it.resetDetected }) add(DpiType.ACTIVE_PROBING)
            if (probes.count { !it.success } >= 4) add(DpiType.PROTOCOL_SIGNATURE)
            if (isEmpty() && failed > 0) add(DpiType.UNKNOWN)
        }
        return DetectionResult(level, types, probes, currentTimeMillis())
    }

    private suspend fun probeOne(host: String): ProbeResult {
        val sample = ghostHttpSample("https://$host/", "HEAD", 3500, 0)
        val ok = sample.ok
        return ProbeResult(
            target = host,
            success = ok,
            latencyMs = sample.latencyMs,
            resetDetected = !ok && sample.latencyMs < 200,
            sniBlocked = !ok && sample.latencyMs in 200..1500,
            fingerprintRejected = false,
        )
    }
}
