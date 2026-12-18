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
    fun routingRulesArePreservedInShareLinksAndPassedToTheNativeCore() {
        val original = AetherProfile(
            routeBlock = "ads.example\nkeyword:tracker",
            routeDirect = "private\n10.0.0.0/8, full:intranet.example",
        )

        val link = AetherLinkParser.toShareLink(original)
        val parsed = AetherLinkParser.parse(link)

        assertEquals(original.routeBlock, parsed?.routeBlock)
        assertEquals(original.routeDirect, parsed?.routeDirect)

        val arguments = AetherCoreManager.buildArguments(parsed!!)
        assertTrue(arguments.containsAll(listOf(
            "--route-block", original.routeBlock,
            "--route-direct", original.routeDirect,
        )))
    }

    @Test
    fun automaticIpSelectionSurvivesAetherLinkImport() {
        val parsed = AetherLinkParser.parse("aether://?protocol=masque&ip=auto")
        assertEquals(AetherIpVersion.AUTO, parsed?.ipVersion)
        assertTrue(AetherCoreManager.buildArguments(parsed!!).containsAll(listOf("--ip", "both")))
    }

    @Test
    fun androidAetherAbiMatrixIsExplicit() {
        assertTrue(AetherCoreManager.isAbiSupported("arm64-v8a"))
        assertTrue(AetherCoreManager.isAbiSupported("armeabi-v7a"))
        assertTrue(AetherCoreManager.isAbiSupported("x86_64"))
        assertFalse(AetherCoreManager.isAbiSupported("x86"))
    }

    @Test
    fun advancedAetherSettingsReachTheNativeCli() {
        val args = AetherCoreManager.buildArguments(
            AetherProfile(
                protocol = AetherProtocol.MASQUE,
                transport = AetherTransport.HTTP2,
                tor = AetherTor.INSIDE,
                psiphon = AetherPsiphon.INSIDE,
                fragment = true,
                fragmentSize = "8-16",
                fragmentDelay = "2-10",
                ech = true,
                echDns = "https://resolver.example/dns-query",
                echDomain = "cloudflare-ech.com",
                dns = "1.1.1.1,8.8.8.8",
                opener = "stun",
                tlsFingerprint = "firefox",
                torBridges = "own",
                torBridgeLines = "obfs4 192.0.2.1:443 cert=sample",
                psiphonMode = "cdn",
                psiphonTactics = "off",
                psiphonCdnIps = "192.0.2.2",
                psiphonCdnSni = "front.example",
                psiphonCdnSets = "cloudflare,fastly",
                psiphonRegion = "DE",
            ),
        )
        assertTrue(args.containsAll(listOf("--tor", "--psiphon")))
        // Custom bridge lines are delivered through AETHER_TOR_BRIDGE_FILE, not CLI arguments.
        assertFalse(args.contains("--tor-bridge"))
        assertTrue(args.containsAll(listOf(
            "--dns", "1.1.1.1,8.8.8.8",
            "--tls-groups", "X25519MLKEM768:X25519:P-256:P-384:P-521",
            "--fragment-size", "8-16",
            "--fragment-delay", "2-10",
            "--ech-dns", "https://resolver.example/dns-query",
            "--ech-domain", "cloudflare-ech.com",
            "--psiphon-mode", "cdn",
            "--psiphon-tactics", "0",
            "--psiphon-cdn-sni", "front.example",
            "--psiphon-cdn-sets", "cloudflare,fastly",
            "--psiphon-region", "DE",
        )))
        assertFalse(args.contains("--opener"))

        val h3Args = AetherCoreManager.buildArguments(
            AetherProfile(
                protocol = AetherProtocol.MASQUE,
                transport = AetherTransport.HTTP3,
                opener = "stun",
                tlsFingerprint = "firefox",
            ),
        )
        assertTrue(h3Args.containsAll(listOf("--h3", "--opener", "stun")))
        assertFalse(h3Args.contains("--fragment"))
    }

    @Test
    fun tlsFingerprintPresetEmitsCoreOptions() {
        val chrome = AetherTlsFingerprint.arguments("chrome")
        assertTrue(chrome.containsAll(listOf("--tls-ciphers", "--tls-groups", "--tls-sigalgs", "--tls-trust-anchors")))
        val firefox = AetherTlsFingerprint.arguments("firefox")
        assertTrue(firefox.containsAll(listOf("--tls13-ciphers", "--tls-key-shares", "--tls-cert-compression")))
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
            opener = "stun",
            tlsFingerprint = "firefox",
            nat64 = "NL",
            dns = "1.1.1.1,8.8.8.8",
            echDns = "https://resolver.example/dns-query",
            echDomain = "cloudflare-ech.com",
            fragmentSize = "8-16",
            fragmentDelay = "2-10",
            torBridges = "own",
            torBridgeLines = "obfs4 192.0.2.1:443 cert=sample",
            torRelays = "only",
            psiphonMode = "cdn",
            psiphonTactics = "off",
            psiphonCdnIps = "192.0.2.2",
            psiphonCdnSni = "front.example",
            psiphonCdnSets = "cloudflare,fastly",
            psiphonRegion = "DE",
        )
        val parsed = AetherLinkParser.parse(AetherLinkParser.toShareLink(original))
        assertEquals(original.protocol, parsed?.protocol)
        assertEquals(original.endpoint, parsed?.endpoint)
        assertEquals(original.innerEndpoint, parsed?.innerEndpoint)
        assertEquals(original.masqueSni, parsed?.masqueSni)
        assertEquals(original.tor, parsed?.tor)
        assertEquals(original.psiphon, parsed?.psiphon)
        assertEquals(original.opener, parsed?.opener)
        assertEquals(original.tlsFingerprint, parsed?.tlsFingerprint)
        assertEquals(original.nat64, parsed?.nat64)
        assertEquals(original.dns, parsed?.dns)
        assertEquals(original.echDns, parsed?.echDns)
        assertEquals(original.echDomain, parsed?.echDomain)
        assertEquals(original.fragmentSize, parsed?.fragmentSize)
        assertEquals(original.fragmentDelay, parsed?.fragmentDelay)
        assertEquals(original.torBridges, parsed?.torBridges)
        assertEquals(original.torBridgeLines, parsed?.torBridgeLines)
        assertEquals(original.torRelays, parsed?.torRelays)
        assertEquals(original.psiphonMode, parsed?.psiphonMode)
        assertEquals(original.psiphonTactics, parsed?.psiphonTactics)
        assertEquals(original.psiphonCdnIps, parsed?.psiphonCdnIps)
        assertEquals(original.psiphonCdnSni, parsed?.psiphonCdnSni)
        assertEquals(original.psiphonCdnSets, parsed?.psiphonCdnSets)
        assertEquals(original.psiphonRegion, parsed?.psiphonRegion)
    }
    

    @Test
    fun smartListenerAllocatorReturnsAValidBasePort() {
        val port = AetherCoreManager.allocateListenPort()
        assertTrue(port in 1024..65532)
    }

    @Test
    fun endpointParserAcceptsIpv6AndRejectsInvalidPorts() {
        assertEquals(
            AetherEndpoint("2001:db8::1", 443),
            AetherEndpoint.parse("[2001:db8::1]:443"),
        )
        assertNull(AetherEndpoint.parse("example.com:70000"))
        assertNull(AetherEndpoint.parse("2001:db8::1:443"))
        assertNull(AetherEndpoint.parse("example.com:0"))
    }

    @Test
    fun reverseCarrierAndOnlyModesAreValidatedBeforeLaunch() {
        val unsupported = runCatching {
            AetherCoreManager.buildArguments(
                AetherProfile(protocol = AetherProtocol.GOOL, psiphon = AetherPsiphon.REVERSE),
            )
        }.exceptionOrNull()
        assertNotNull(unsupported)

        val conflictingOnlyModes = runCatching {
            AetherCoreManager.buildArguments(
                AetherProfile(protocol = AetherProtocol.MASQUE, tor = AetherTor.ONLY, psiphon = AetherPsiphon.ONLY),
            )
        }.exceptionOrNull()
        assertNotNull(conflictingOnlyModes)

        val validReverse = AetherCoreManager.buildArguments(
            AetherProfile(protocol = AetherProtocol.WG_OVER_MASQUE, tor = AetherTor.REVERSE),
        )
        assertTrue(validReverse.contains("--tor-reverse"))
    }

    @Test
    fun aetherShareLinkCodecPreservesIpv6EndpointAndEncodedBridgeLines() {
        val link = dev.cluvex.zedsecure.domain.config.AetherShareLink.build(
            name = "IPv6 & test",
            protocol = "masque",
            transport = "h3",
            tor = "inside",
            psiphon = "off",
            scan = "balanced",
            ip = "v6",
            endpoint = "[2001:db8::1]:443",
            innerEndpoint = "",
            listenPort = "10819",
            exitCountry = "",
            handshakeVia = "",
            obfuscation = "",
            masqueSni = "",
            fragment = false,
            ech = false,
            torBridges = "own",
            torBridgeLines = "obfs4 192.0.2.1:443 cert=sample\n# ignored",
        )
        val info = dev.cluvex.zedsecure.domain.config.AetherShareLink.inspect(link)
        assertEquals("IPv6 & test", info?.name)
        assertEquals("[2001:db8::1]:443", info?.endpoint)
        assertEquals("own", dev.cluvex.zedsecure.domain.config.AetherShareLink.parameter(link, "tor-bridges"))
        assertEquals(
            "obfs4 192.0.2.1:443 cert=sample\n# ignored",
            dev.cluvex.zedsecure.domain.config.AetherShareLink.parameter(link, "tor-bridge-lines"),
        )
        val parsed = AetherLinkParser.parse(link)
        assertEquals(AetherEndpoint("2001:db8::1", 443), AetherEndpoint.parse(parsed?.endpoint))
        assertEquals("IPv6 & test", parsed?.remark)

        val deepLink = dev.cluvex.zedsecure.domain.config.DeepLinkParser.parse(link)
        assertTrue(deepLink is dev.cluvex.zedsecure.domain.config.DeepLinkRequest.ConfigText)
        assertEquals(
            link,
            (deepLink as dev.cluvex.zedsecure.domain.config.DeepLinkRequest.ConfigText).text,
        )
    }


    @Test
    fun internalPsiphonAndTorRunTogetherOnDistinctAetherListeners() {
        val profile = AetherProfile(
            protocol = AetherProtocol.MASQUE,
            transport = AetherTransport.HTTP2,
            tor = AetherTor.INSIDE,
            psiphon = AetherPsiphon.INSIDE,
            listenPort = 12020,
        )
        val args = AetherCoreManager.buildArguments(profile)
        assertTrue(args.containsAll(listOf(
            "--bind", "127.0.0.1:12021",
            "--psiphon", "--psiphon-bind", "127.0.0.1:12020",
            "--tor", "--tor-bind", "127.0.0.1:12022",
        )))
        assertEquals(12022, AetherCoreManager.torListenerPort(profile))
    }


    @Test
    fun readinessTimeoutCoversEachInternalCarrierBootstrap() {
        assertEquals(
            120_000L,
            AetherCoreManager.readinessTimeoutMs(AetherProfile()),
        )
        assertEquals(
            210_000L,
            AetherCoreManager.readinessTimeoutMs(AetherProfile(psiphon = AetherPsiphon.INSIDE)),
        )
        assertEquals(
            480_000L,
            AetherCoreManager.readinessTimeoutMs(AetherProfile(tor = AetherTor.INSIDE)),
        )
        assertEquals(
            480_000L,
            AetherCoreManager.readinessTimeoutMs(
                AetherProfile(tor = AetherTor.INSIDE, psiphon = AetherPsiphon.INSIDE),
            ),
        )
    }


}
