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
            GhostCoreAdapterCatalog.State.CONFIGURED,
            supported.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT }.state,
        )
        assertEquals(
            GhostCoreAdapterCatalog.State.NOT_SUPPORTED,
            unsupportedFingerprint.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT }.state,
        )
    }

    @Test
    fun xrayConfigReportsConfiguredFragmentAndFingerprint() {
        val config = """
            {
              "outbounds": [
                {
                  "tag": "fragment",
                  "protocol": "freedom",
                  "settings": { "fragment": { "packets": "tlshello", "length": "10-20", "interval": "10-20" } }
                },
                {
                  "tag": "proxy",
                  "protocol": "vless",
                  "streamSettings": {
                    "network": "tcp",
                    "security": "tls",
                    "tlsSettings": { "serverName": "example.test", "fingerprint": "chrome" }
                  }
                }
              ]
            }
        """.trimIndent()

        val report = GhostCoreAdapterCatalog.forXrayConfig(config)

        assertEquals(
            GhostCoreAdapterCatalog.State.CONFIGURED,
            report.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FRAGMENTATION }.state,
        )
        assertEquals(
            GhostCoreAdapterCatalog.State.CONFIGURED,
            report.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT }.state,
        )
        assertTrue(report.features.filter {
            it.feature == GhostCoreAdapterCatalog.Feature.PACKET_DESYNCHRONIZATION ||
                it.feature == GhostCoreAdapterCatalog.Feature.DECOY_OR_MORPHING
        }.all { it.state == GhostCoreAdapterCatalog.State.NOT_SUPPORTED })
    }

    @Test
    fun sniSpoofWrapperReadsNestedXrayConfig() {
        val config = """
            {
              "xray": {
                "outbounds": [
                  {
                    "tag": "proxy",
                    "protocol": "vless",
                    "streamSettings": {
                      "network": "tcp",
                      "security": "reality",
                      "realitySettings": { "fingerprint": "firefox" }
                    }
                  }
                ]
              },
              "sni": { "fakeSni": "front.example", "cleanIp": "192.0.2.1" }
            }
        """.trimIndent()

        val report = GhostCoreAdapterCatalog.forXrayConfig(config, sniSpoof = true)

        assertEquals("SNI Spoof / Xray", report.coreNameFa)
        assertEquals(
            GhostCoreAdapterCatalog.State.CONFIGURED,
            report.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT }.state,
        )
    }

    @Test
    fun singBoxConfigReportsOnlyTlsCapableOutboundFeatures() {
        val config = """
            {
              "outbounds": [
                {
                  "type": "vless",
                  "tls": {
                    "enabled": true,
                    "server_name": "example.test",
                    "fragment": true,
                    "record_fragment": true,
                    "utls": { "enabled": true, "fingerprint": "chrome" }
                  }
                },
                {
                  "type": "tuic",
                  "tls": {
                    "enabled": true,
                    "fragment": true,
                    "record_fragment": true,
                    "utls": { "enabled": true, "fingerprint": "chrome" }
                  }
                },
                {
                  "type": "naive",
                  "tls": {
                    "enabled": true,
                    "fragment": true,
                    "record_fragment": true,
                    "utls": { "enabled": true, "fingerprint": "chrome" }
                  }
                }
              ]
            }
        """.trimIndent()

        val report = GhostCoreAdapterCatalog.forSingBoxConfig(config)

        assertEquals(
            GhostCoreAdapterCatalog.State.CONFIGURED,
            report.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FRAGMENTATION }.state,
        )
        assertEquals(
            GhostCoreAdapterCatalog.State.CONFIGURED,
            report.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT }.state,
        )
    }

    @Test
    fun singBoxConfigWithCompatibleTlsButNoGhostOptionsReportsConditional() {
        val config = """
            {
              "outbounds": [
                {
                  "type": "trojan",
                  "tls": { "enabled": true, "server_name": "example.test" }
                }
              ]
            }
        """.trimIndent()

        val report = GhostCoreAdapterCatalog.forSingBoxConfig(config)

        assertEquals(
            GhostCoreAdapterCatalog.State.CONDITIONAL,
            report.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FRAGMENTATION }.state,
        )
        assertEquals(
            GhostCoreAdapterCatalog.State.CONDITIONAL,
            report.features.first { it.feature == GhostCoreAdapterCatalog.Feature.TLS_FINGERPRINT }.state,
        )
    }

    @Test
    fun unreadableEngineConfigsAreReportedAsUnknown() {
        val xray = GhostCoreAdapterCatalog.forXrayConfig("not-json")
        val singBox = GhostCoreAdapterCatalog.forSingBoxConfig("{}")

        assertTrue(xray.features.all { it.state == GhostCoreAdapterCatalog.State.UNKNOWN })
        assertTrue(singBox.features.all { it.state == GhostCoreAdapterCatalog.State.UNKNOWN })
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
            assertTrue(report.features.all { it.state == GhostCoreAdapterCatalog.State.LIFECYCLE_ONLY })
        }
    }

    @Test
    fun systemIkev2IsExplicitlyUnsupported() {
        val report = GhostCoreAdapterCatalog.forKind("ikev2")
        assertEquals(false, report.lifecycleManaged)
        assertTrue(report.features.all { it.state == GhostCoreAdapterCatalog.State.NOT_SUPPORTED })
    }

    @Test
    fun wireGuardAndAmneziaAreLifecycleOnly() {
        listOf("wireguard", "amneziawg").forEach { kind ->
            val report = GhostCoreAdapterCatalog.forKind(kind)
            assertTrue(report.lifecycleManaged)
            assertTrue(report.features.all {
                it.state == GhostCoreAdapterCatalog.State.LIFECYCLE_ONLY
            })
        }
    }

    @Test
    fun standaloneQuicAndNaiveProtocolsAreNotSupported() {
        listOf("hysteria2", "hysteria", "tuic", "naive").forEach { kind ->
            val report = GhostCoreAdapterCatalog.forKind(kind)
            assertEquals(false, report.lifecycleManaged)
            assertTrue(report.features.all {
                it.state == GhostCoreAdapterCatalog.State.NOT_SUPPORTED
            })
        }
    }

    @Test
    fun unknownCoreIsNotReportedAsSupported() {
        val report = GhostCoreAdapterCatalog.forKind("future-core")
        assertTrue(report.features.all { it.state == GhostCoreAdapterCatalog.State.UNKNOWN })
    }
}
