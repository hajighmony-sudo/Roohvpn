package dev.cluvex.zedsecure.core.aether

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AetherPortTest {

    @Test
    fun scannerParsesAllNativeEndpointForms() {
        val wg = AetherScanner.parse(
            AetherProtocol.WG,
            "selected WireGuard endpoint 162.159.192.1:2408",
        )
        assertEquals(AetherEndpoint("162.159.192.1", 2408), wg?.endpoint)

        val masque = AetherScanner.parse(
            AetherProtocol.MASQUE,
            "selected MASQUE gateway 162.159.193.2:443",
        )
        assertEquals(AetherEndpoint("162.159.193.2", 443), masque?.endpoint)

        val gool = AetherScanner.parse(
            AetherProtocol.GOOL,
            "using cloudflare edge 162.159.193.3:443 (outer) and 162.159.192.3:2408 (inner)",
        )
        assertEquals(AetherEndpoint("162.159.193.3", 443), gool?.endpoint)
        assertEquals(AetherEndpoint("162.159.192.3", 2408), gool?.innerHop)

        val mim = AetherScanner.parse(
            AetherProtocol.MIM,
            "masque-in-masque ready: 162.159.193.4:443 (outer) and 162.159.193.5:443 (inner)",
        )
        assertEquals(AetherEndpoint("162.159.193.4", 443), mim?.endpoint)
        assertEquals(AetherEndpoint("162.159.193.5", 443), mim?.innerHop)

        val wgOverMasque = AetherScanner.parse(
            AetherProtocol.WG_OVER_MASQUE,
            "gool ready: masque 162.159.193.6:443 carries wireguard 162.159.192.6:2408",
        )
        assertEquals(AetherEndpoint("162.159.193.6", 443), wgOverMasque?.endpoint)
        assertNull(wgOverMasque?.innerHop)
    }

    @Test
    fun classicGoolAndWireGuardOverMasqueUseDifferentCliModes() {
        val classic = AetherCoreManager.buildArguments(
            AetherProfile(protocol = AetherProtocol.GOOL, endpoint = null, innerEndpoint = null),
        )
        assertTrue(classic.containsAll(listOf("--protocol", "gool", "--gool-classic", "--wiw-scan")))
        assertFalse(classic.contains("--gool-peer"))

        val wgOverMasque = AetherCoreManager.buildArguments(
            AetherProfile(
                protocol = AetherProtocol.WG_OVER_MASQUE,
                endpoint = "162.159.193.7:443",
                innerEndpoint = "162.159.192.7:2408",
            ),
        )
        assertTrue(wgOverMasque.containsAll(listOf("--protocol", "gool", "--peer", "162.159.193.7:443", "--gool-peer", "162.159.192.7:2408")))
        assertFalse(wgOverMasque.contains("--gool-classic"))
    }

    @Test
    fun inTunnelCarrierListenerIsTheAppFacingListener() {
        val tor = AetherCoreManager.buildArguments(
            AetherProfile(protocol = AetherProtocol.MASQUE, tor = AetherTor.INSIDE, listenPort = 12000),
        )
        assertTrue(tor.containsAll(listOf("--bind", "127.0.0.1:12001", "--tor-bind", "127.0.0.1:12000")))

        val psiphon = AetherCoreManager.buildArguments(
            AetherProfile(protocol = AetherProtocol.MASQUE, psiphon = AetherPsiphon.INSIDE, listenPort = 12010),
        )
        assertTrue(psiphon.containsAll(listOf("--bind", "127.0.0.1:12011", "--psiphon-bind", "127.0.0.1:12010")))
    }

    @Test
    fun reverseCarrierRejectsUnsupportedWireGuardModes() {
        val error = runCatching {
            AetherCoreManager.buildArguments(
                AetherProfile(protocol = AetherProtocol.WG, tor = AetherTor.REVERSE),
            )
        }.exceptionOrNull()
        assertNotNull(error)
    }

    @Test
    fun identityParserDoesNotReadPrivateKeyAsIdentity() {
        val identityText = listOf(
            "private_key = \"\"\"",
            "hidden-private-value",
            "\"\"\"",
            "device_id = \"device-123\"",
            "ipv4 = \"172.16.0.2\"",
            "ipv6 = \"2606:4700:110:8a4c::2\"",
        ).joinToString("\n")
        val parsed = AetherIdentityManager.parseIdentity(identityText)
        assertEquals("device-123", parsed?.deviceId)
        assertEquals("172.16.0.2", parsed?.ipv4)
        assertEquals("2606:4700:110:8a4c::2", parsed?.ipv6)
        assertNull(AetherIdentityManager.parseIdentity("private_key = \"secret\""))
    }

    @Test
    fun aetherShareLinksCreateFirstClassProfiles() {
        val link = dev.cluvex.zedsecure.domain.config.AetherShareLink.build(
            name = "Test Aether",
            protocol = "wg-over-masque",
            transport = "h2",
            tor = "inside",
            psiphon = "off",
            scan = "balanced",
            ip = "v4",
            endpoint = "162.159.193.9:443",
            innerEndpoint = "162.159.192.9:2408",
            listenPort = "12019",
            exitCountry = "DE",
            handshakeVia = "",
            obfuscation = "",
            masqueSni = "www.cloudflare.com",
            fragment = true,
            ech = true,
        )
        val profile = dev.cluvex.zedsecure.domain.config.VpnProfile.fromAnyLink(
            link = link,
            id = "aether-test",
            addedAt = 1L,
        )
        assertTrue(profile.isAether)
        assertTrue(profile.isManagedTunnel)
        assertEquals("Aether", profile.engineLabel)
        assertEquals(link, profile.rawPayload())
        assertEquals("DE", profile.countryCode)
        val parsed = AetherLinkParser.parse(profile.rawPayload().orEmpty())
        assertEquals(AetherProtocol.WG_OVER_MASQUE, parsed?.protocol)
        assertEquals(12019, parsed?.listenPort)
        assertEquals("162.159.192.9:2408", parsed?.innerEndpoint)
    }

    @Test
    fun androidAetherAbiMatrixIsExplicit() {
        assertTrue(AetherCoreManager.isAbiSupported("arm64-v8a"))
        assertTrue(AetherCoreManager.isAbiSupported("armeabi-v7a"))
        assertTrue(AetherCoreManager.isAbiSupported("x86_64"))
        assertFalse(AetherCoreManager.isAbiSupported("x86"))
    }

    @Test
    fun shareLinksKeepTwoHopAndMasqueSniSettings() {
        val original = AetherProfile(
            protocol = AetherProtocol.WG_OVER_MASQUE,
            endpoint = "162.159.193.8:443",
            innerEndpoint = "162.159.192.8:2408",
            masqueSni = "www.cloudflare.com",
            tor = AetherTor.INSIDE,
            psiphon = AetherPsiphon.REVERSE,
        )
        val parsed = AetherLinkParser.parse(AetherLinkParser.toShareLink(original))
        assertEquals(original.protocol, parsed?.protocol)
        assertEquals(original.endpoint, parsed?.endpoint)
        assertEquals(original.innerEndpoint, parsed?.innerEndpoint)
        assertEquals(original.masqueSni, parsed?.masqueSni)
        assertEquals(original.tor, parsed?.tor)
        assertEquals(original.psiphon, parsed?.psiphon)
    }
}
