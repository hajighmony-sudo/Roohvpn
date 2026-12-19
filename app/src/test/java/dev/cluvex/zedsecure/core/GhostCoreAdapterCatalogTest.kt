package dev.cluvex.zedsecure.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostCoreAdapterCatalogTest {

    @Test
    fun xrayAndSniSpoofExposeOnlyTlsAdapterCapabilities() {
        val xray = GhostCoreAdapterCatalog.forKind("xray")
        val sni = GhostCoreAdapterCatalog.forKind("sni-spoof")

        assertEquals("xray-fragment-utls", xray.adapterId)
        assertEquals("xray-fragment-utls", sni.adapterId)
        assertEquals(
            GhostCoreAdapterCatalog.State.CONDITIONAL,
            xray.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FRAGMENTATION }.state,
        )
        assertTrue(
            xray.features.filter { it.feature in setOf(
                GhostCoreAdapterCatalog.Feature.PACKET_DESYNCHRONIZATION,
                GhostCoreAdapterCatalog.Feature.DECOY_OR_MORPHING,
                GhostCoreAdapterCatalog.Feature.KERNEL_ZERO_COPY,
                GhostCoreAdapterCatalog.Feature.QUEUE_DISCIPLINE,
            ) }.all { it.state == GhostCoreAdapterCatalog.State.NOT_SUPPORTED },
        )
    }

    @Test
    fun singBoxAdapterIsLimitedToCompatibleTlsOutbounds() {
        val report = GhostCoreAdapterCatalog.forKind("sing-box")
        assertEquals("sing-box-tls", report.adapterId)
        assertTrue(report.features.filter {
            it.feature == GhostCoreAdapterCatalog.Feature.TLS_FRAGMENTATION ||
                it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT
        }.all { it.state == GhostCoreAdapterCatalog.State.CONDITIONAL })
    }

    @Test
    fun aetherAdapterIsLimitedToMasque() {
        val report = GhostCoreAdapterCatalog.forKind("aether")
        assertEquals("aether-masque", report.adapterId)
        assertTrue(report.features.filter {
            it.feature == GhostCoreAdapterCatalog.Feature.TLS_FRAGMENTATION ||
                it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT
        }.all { it.state == GhostCoreAdapterCatalog.State.CONDITIONAL })
    }

    @Test
    fun aetherWireGuardDoesNotReportMasqueTlsFeatures() {
        val report = GhostCoreAdapterCatalog.forAetherProfile(
            dev.cluvex.zedsecure.core.aether.AetherProfile(
                protocol = dev.cluvex.zedsecure.core.aether.AetherProtocol.WG,
            ),
        )

        assertTrue(report.features.filter {
            it.feature == GhostCoreAdapterCatalog.Feature.TLS_FRAGMENTATION ||
                it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT
        }.all { it.state == GhostCoreAdapterCatalog.State.NOT_SUPPORTED })
    }

    @Test
    fun aetherMasqueReportsOnlySupportedTlsFeatures() {
        val supported = GhostCoreAdapterCatalog.forAetherProfile(
            dev.cluvex.zedsecure.core.aether.AetherProfile(
                protocol = dev.cluvex.zedsecure.core.aether.AetherProtocol.MASQUE,
                tlsFingerprint = "chrome",
            ),
        )
        val unsupportedFingerprint = GhostCoreAdapterCatalog.forAetherProfile(
            dev.cluvex.zedsecure.core.aether.AetherProfile(
                protocol = dev.cluvex.zedsecure.core.aether.AetherProtocol.MASQUE,
                tlsFingerprint = "safari",
            ),
        )

        assertEquals(
            GhostCoreAdapterCatalog.State.CONDITIONAL,
            supported.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FRAGMENTATION }.state,
        )
        assertEquals(
            GhostCoreAdapterCatalog.State.CONDITIONAL,
            supported.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT }.state,
        )
        assertEquals(
            GhostCoreAdapterCatalog.State.NOT_SUPPORTED,
            unsupportedFingerprint.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT }.state,
        )
    }

    @Test
    fun crossChainDelegatesCapabilityToEachMember() {
        val report = GhostCoreAdapterCatalog.forKind("cross-chain")
        assertTrue(report.features.all { it.state == GhostCoreAdapterCatalog.State.DELEGATED })
    }

    @Test
    fun otherCoresDoNotClaimGhostConfigSupport() {
        listOf("openconnect", "psiphon", "tor", "ssh", "dns-tunnel", "masterdns").forEach { kind ->
            val report = GhostCoreAdapterCatalog.forKind(kind)
            assertTrue(report.lifecycleManaged)
            assertTrue(report.features.all { it.state == GhostCoreAdapterCatalog.State.NOT_SUPPORTED })
        }
    }

    @Test
    fun systemIkev2IsExplicitlyUnsupported() {
        val report = GhostCoreAdapterCatalog.forKind("ikev2")
        assertEquals(false, report.lifecycleManaged)
        assertTrue(report.features.all { it.state == GhostCoreAdapterCatalog.State.NOT_SUPPORTED })
    }

    @Test
    fun unknownCoreIsNotReportedAsSupported() {
        val report = GhostCoreAdapterCatalog.forKind("future-core")
        assertTrue(report.features.all { it.state == GhostCoreAdapterCatalog.State.UNKNOWN })
    }
}
