package dev.cluvex.zedsecure.core.aether

import com.roohvpn.ghost.GhostModConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AetherGhostAdapterTest {

    @Test
    fun masqueFragmentationUsesHttp2AndConfiguredFingerprint() {
        val profile = AetherProfile(
            protocol = AetherProtocol.MASQUE,
            transport = AetherTransport.HTTP3,
            tlsFingerprint = "firefox",
        )
        val ghost = GhostModConfig(
            enabled = true,
            manual = GhostModConfig.Manual(
                fragmentation = true,
                utlsMimicry = true,
                utlsFingerprint = "chrome",
            ),
        )

        val adapted = AetherGhostAdapter.apply(profile, ghost)

        assertEquals(AetherTransport.HTTP2, adapted.transport)
        assertTrue(adapted.fragment)
        assertEquals("chrome", adapted.tlsFingerprint)
    }

    @Test
    fun unsupportedGlobalFingerprintDoesNotReplaceAetherPreset() {
        val profile = AetherProfile(
            protocol = AetherProtocol.MASQUE,
            transport = AetherTransport.HTTP3,
            tlsFingerprint = "firefox",
        )
        val ghost = GhostModConfig(
            enabled = true,
            manual = GhostModConfig.Manual(
                fragmentation = false,
                utlsMimicry = true,
                utlsFingerprint = "safari",
            ),
        )

        val adapted = AetherGhostAdapter.apply(profile, ghost)

        assertEquals("firefox", adapted.tlsFingerprint)
        assertEquals(AetherTransport.HTTP3, adapted.transport)
    }

    @Test
    fun aetherFingerprintSupportListMatchesArgumentBuilder() {
        assertTrue(AetherTlsFingerprint.supports("chrome"))
        assertTrue(AetherTlsFingerprint.supports("firefox"))
        assertFalse(AetherTlsFingerprint.supports("safari"))
        assertFalse(AetherTlsFingerprint.supports("edge"))
    }

    @Test
    fun disabledGhostPreservesAetherProfile() {
        val profile = AetherProfile(
            protocol = AetherProtocol.MASQUE,
            transport = AetherTransport.HTTP3,
            fragment = false,
            tlsFingerprint = "firefox",
        )

        assertEquals(profile, AetherGhostAdapter.apply(profile, GhostModConfig()))
    }

    @Test
    fun wireGuardOnlyDoesNotReceiveMasqueTlsOptions() {
        val profile = AetherProfile(
            protocol = AetherProtocol.WG,
            transport = AetherTransport.HTTP3,
            fragment = false,
            tlsFingerprint = "firefox",
        )
        val ghost = GhostModConfig(
            enabled = true,
            manual = GhostModConfig.Manual(
                fragmentation = true,
                utlsMimicry = true,
                utlsFingerprint = "chrome",
            ),
        )

        val adapted = AetherGhostAdapter.apply(profile, ghost)

        assertEquals(profile, adapted)
        assertFalse(adapted.fragment)
    }
}
