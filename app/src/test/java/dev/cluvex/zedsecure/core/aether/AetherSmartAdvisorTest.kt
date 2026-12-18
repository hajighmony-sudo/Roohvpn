package dev.cluvex.zedsecure.core.aether

import org.junit.Assert.assertEquals
import org.junit.Test

class AetherSmartAdvisorTest {
    @Test
    fun meteredCellularPrefersMasque() {
        val result = AetherSmartAdvisor.recommend(
            AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 20_000,
        )
        assertEquals(AetherProtocol.MASQUE, result.first)
        assertEquals(AetherTransport.HTTP3, result.second)
    }

    @Test
    fun slowCellularPrefersMasque() {
        val result = AetherSmartAdvisor.recommend(
            AetherSmartAdvisor.Access.CELLULAR,
            metered = false,
            downstreamKbps = 1_500,
        )
        assertEquals(AetherProtocol.MASQUE, result.first)
    }

    @Test
    fun wifiAndEthernetKeepWireGuardAsInitialChoice() {
        for (access in listOf(
            AetherSmartAdvisor.Access.WIFI,
            AetherSmartAdvisor.Access.ETHERNET,
        )) {
            val result = AetherSmartAdvisor.recommend(access, metered = false, downstreamKbps = 50_000)
            assertEquals(AetherProtocol.WG, result.first)
        }
    }

    @Test
    fun unknownAndOfflineNetworksUseSafeDefault() {
        for (access in listOf(
            AetherSmartAdvisor.Access.OTHER,
            AetherSmartAdvisor.Access.OFFLINE,
        )) {
            val result = AetherSmartAdvisor.recommend(access, metered = true, downstreamKbps = 0)
            assertEquals(AetherProtocol.WG, result.first)
        }
    }
    @Test
    fun smartProfileLeavesEndpointAndSniForValidatedNativeScan() {
        val assessment = AetherSmartAdvisor.Assessment(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 8_000,
            upstreamKbps = 1_000,
            recommendedProtocol = AetherProtocol.MASQUE,
            recommendedTransport = AetherTransport.HTTP3,
            reason = "metered cellular",
        )
        val profile = AetherSmartAdvisor.profileFor(assessment, listenPort = 12000)
        assertEquals("Aether Smart", profile.remark)
        assertEquals(AetherProtocol.MASQUE, profile.protocol)
        assertEquals(AetherTransport.HTTP3, profile.transport)
        assertEquals(AetherScanMode.BALANCED, profile.scanMode)
        assertEquals(AetherIpVersion.AUTO, profile.ipVersion)
        assertEquals(12000, profile.listenPort)
        assertEquals(null, profile.endpoint)
        assertEquals(null, profile.masqueSni)
        assertEquals(AetherTor.OFF, profile.tor)
        assertEquals(AetherPsiphon.OFF, profile.psiphon)
    }

    @Test
    fun smartProfileClampsInvalidLocalPort() {
        val assessment = AetherSmartAdvisor.Assessment(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 50_000,
            upstreamKbps = 10_000,
            recommendedProtocol = AetherProtocol.WG,
            recommendedTransport = AetherTransport.HTTP3,
            reason = "wifi",
        )
        assertEquals(10819, AetherSmartAdvisor.profileFor(assessment, 80).listenPort)
    }

}
