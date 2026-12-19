package com.roohvpn.ghost

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostModConfigTest {

    @Test
    fun unsupportedNativeFeaturesAreOffByDefault() {
        val manual = GhostModConfig.Manual()

        assertFalse(manual.ttlFakePackets)
        assertFalse(manual.desynchronization)
        assertFalse(manual.reality)
        assertFalse(manual.xtlsVision)
        assertFalse(manual.protocolWrapping)
        assertFalse(manual.junkShape)
        assertFalse(manual.iranianMorphing)
        assertFalse(manual.decoyTraffic)
        assertFalse(manual.covertChannel)
        assertFalse(manual.ephemeralEnabled)
        assertFalse(manual.iranianDecoyEnabled)
        assertFalse(manual.hybridDecoy)
        assertFalse(manual.zeroCopyEnabled)
        assertFalse(manual.fqCodelEnabled)
        assertFalse(manual.tcpNodelay)
        assertFalse(manual.udpBatchIo)
        assertEquals(0, manual.morphPercentage)
        assertEquals(0, manual.iranianDecoyPercentage)
        assertEquals(0, manual.maxEphemeralTunnels)
    }

    @Test
    fun supportedTlsOptionsRemainAvailableByDefault() {
        val manual = GhostModConfig.Manual()

        assertTrue(manual.fragmentation)
        assertTrue(manual.utlsMimicry)
        assertEquals("chrome", manual.utlsFingerprint)
    }

    @Test
    fun intensityLevelsClampToValidRange() {
        assertEquals("low", GhostModConfig(intensity = -10).intensityLevel())
        assertEquals("medium", GhostModConfig(intensity = 55).intensityLevel())
        assertEquals("high", GhostModConfig(intensity = 120).intensityLevel())
    }
}
