package dev.cluvex.zedsecure.core.aether

import android.content.Context

data class AetherRouteCandidate(
    val scan: AetherScanResult,
    val latencyMs: Long,
)

object AetherRouteSelector {
    /**
     * Tests each candidate with a temporary Aether core and returns the lowest measured latency.
     * Candidates that fail the SOCKS/data-plane probe are excluded.
     */
    suspend fun rank(
        context: Context,
        profile: AetherProfile,
        candidates: List<AetherScanResult>,
        testUrl: String = AetherDelayTester.DEFAULT_TEST_URL,
    ): List<AetherRouteCandidate> {
        val ranked = mutableListOf<AetherRouteCandidate>()
        for (candidate in candidates.distinctBy { it.endpoint to it.innerHop }) {
            val candidateProfile = profile.copy(
                endpoint = candidate.endpoint.toString(),
                innerEndpoint = candidate.innerHop?.toString() ?: profile.innerEndpoint,
                masqueSni = candidate.masqueSni ?: profile.masqueSni,
            )
            val latency = AetherDelayTester.measure(
                context = context,
                profile = candidateProfile,
                testUrl = testUrl,
            )
            if (latency >= 0) ranked += AetherRouteCandidate(candidate, latency)
        }
        return ranked.sortedBy { it.latencyMs }
    }

    suspend fun scanAndSelect(
        context: Context,
        profile: AetherProfile,
        onOutput: (String) -> Unit = {},
        testUrl: String = AetherDelayTester.DEFAULT_TEST_URL,
    ): AetherRouteCandidate? {
        val scanned = AetherScanner.scan(context, profile, onOutput) ?: return null
        return rank(context, profile, listOf(scanned), testUrl).firstOrNull()
    }
}
