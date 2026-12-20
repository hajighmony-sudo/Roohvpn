package com.roohvpn.ghost

import com.roohvpn.ghost.connect.GhostConnectInterceptor.ConnectionPlan
import com.roohvpn.ghost.core.GhostMultiCoreBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostMultiCoreBridgeTest {

    @Test
    fun aetherBridgeReportsConditionalAndDoesNotInventMasqueActivation() {
        val plan = ConnectionPlan(
            ghostActive = true,
            intensity = 90,
            level = "high",
            engineExtras = mapOf(
                "enable_fragmentation" to true,
                "enable_fake_packets" to true,
            ),
        )

        val (extras, report) = GhostMultiCoreBridge.apply(
            engine = GhostMultiCoreBridge.EngineKind.AETHER,
            plan = plan,
            baseExtras = mapOf("zero_copy_enabled" to true),
        )

        assertEquals(GhostMultiCoreBridge.ApplyLevel.CONDITIONAL, report.level)
        assertFalse(extras.containsKey("enable_fake_packets"))
        assertFalse(extras.containsKey("zero_copy_enabled"))
        assertFalse(extras.containsKey("prefer_masque_h2"))
    }

    @Test
    fun wireGuardIsLifecycleOnlyAndReceivesNoGenericTlsOrKernelFeatures() {
        val plan = ConnectionPlan(
            ghostActive = true,
            intensity = 55,
            level = "medium",
            engineExtras = mapOf(
                "force_utls" to true,
                "enable_fragmentation" to true,
                "udp_batch_io" to true,
            ),
        )

        val (extras, report) = GhostMultiCoreBridge.apply(
            GhostMultiCoreBridge.EngineKind.WIREGUARD,
            plan,
        )

        assertEquals(GhostMultiCoreBridge.ApplyLevel.LIFECYCLE_ONLY, report.level)
        assertFalse(extras.containsKey("force_utls"))
        assertFalse(extras.containsKey("enable_fragmentation"))
        assertFalse(extras.containsKey("udp_batch_io"))
        assertTrue(extras["ghost_active"] == true)
    }

    @Test
    fun standaloneQuicAndNaiveProtocolsAreNotSupportedByGenericGhostBridge() {
        val plan = ConnectionPlan(ghostActive = true, intensity = 60, level = "medium")
        listOf(
            GhostMultiCoreBridge.EngineKind.HYSTERIA2,
            GhostMultiCoreBridge.EngineKind.TUIC,
            GhostMultiCoreBridge.EngineKind.NAIVE,
        ).forEach { engine ->
            val (_, report) = GhostMultiCoreBridge.apply(engine, plan)
            assertEquals(GhostMultiCoreBridge.ApplyLevel.NOT_SUPPORTED, report.level)
            assertTrue(report.appliedKeys.isEmpty())
        }
    }

    @Test
    fun unknownEngineIsNotLabeledLifecycleOrSupported() {
        val plan = ConnectionPlan(ghostActive = true, intensity = 20, level = "low")

        val (_, report) = GhostMultiCoreBridge.apply(
            GhostMultiCoreBridge.EngineKind.UNKNOWN,
            plan,
        )

        assertEquals(GhostMultiCoreBridge.ApplyLevel.UNKNOWN, report.level)
    }

    @Test
    fun xrayTlsOptionsAreConditionalNotAutomaticallyConfigured() {
        val plan = ConnectionPlan(
            ghostActive = true,
            intensity = 50,
            level = "medium",
            engineExtras = mapOf("enable_fragmentation" to true),
        )

        val (_, report) = GhostMultiCoreBridge.apply(
            GhostMultiCoreBridge.EngineKind.XRAY,
            plan,
        )

        assertEquals(GhostMultiCoreBridge.ApplyLevel.CONDITIONAL, report.level)
    }
}
