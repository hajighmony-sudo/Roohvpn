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
}
