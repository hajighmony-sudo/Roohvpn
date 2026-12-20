package dev.cluvex.zedsecure.core

import dev.cluvex.zedsecure.core.ghost.DpiLevel
import dev.cluvex.zedsecure.core.ghost.DpiType
import dev.cluvex.zedsecure.core.ghost.GhostDpiDetector
import dev.cluvex.zedsecure.core.ghost.GhostHttpSample
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostDpiDetectorTest {

    @Test
    fun failedHttpProbeIsOnlyAReachabilityAnomaly() = runBlocking {
        val detector = GhostDpiDetector(
            probeTargets = listOf("example.invalid"),
            probe = {
                GhostHttpSample(
                    ok = false,
                    code = -1,
                    latencyMs = 80,
                    bytesRead = 0,
                    bodyMs = 0,
                    error = "timeout",
                )
            },
        )

        val result = detector.detect()

        assertEquals(DpiLevel.INCONCLUSIVE, result.level)
        assertEquals(listOf(DpiType.REACHABILITY_ANOMALY), result.types)
        assertTrue(result.probes.single().success.not())
        assertFalse(result.probes.single().resetDetected)
        assertFalse(result.probes.single().sniBlocked)
        assertFalse(result.probes.single().fingerprintRejected)
    }

    @Test
    fun successfulHttpProbesDoNotClaimDpiIsAbsent() = runBlocking {
        val detector = GhostDpiDetector(
            probeTargets = listOf("example.com"),
            probe = {
                GhostHttpSample(
                    ok = true,
                    code = 200,
                    latencyMs = 42,
                    bytesRead = 0,
                    bodyMs = 42,
                )
            },
        )

        val result = detector.detect()

        assertEquals(DpiLevel.INCONCLUSIVE, result.level)
        assertTrue(result.types.isEmpty())
        assertEquals(1, result.successfulProbeCount)
    }

    @Test
    fun thrownProbeFailureIsConvertedToReachabilityAnomaly() = runBlocking {
        val detector = GhostDpiDetector(
            probeTargets = listOf("example.com"),
            probe = { throw IllegalStateException("test failure") },
        )

        val result = detector.detect()

        assertEquals(DpiLevel.INCONCLUSIVE, result.level)
        assertEquals(listOf(DpiType.REACHABILITY_ANOMALY), result.types)
        assertEquals(1, result.failedProbeCount)
    }
}
