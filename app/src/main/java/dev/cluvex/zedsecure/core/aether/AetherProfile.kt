package dev.cluvex.zedsecure.core.aether

/**
 * Settings owned by the independent Aether core. These are deliberately separate from the
 * application's standalone Psiphon and Tor profile types.
 */
data class AetherProfile(
    val remark: String = "Aether",
    val protocol: AetherProtocol = AetherProtocol.WG,
    val transport: AetherTransport = AetherTransport.HTTP3,
    val tor: AetherTor = AetherTor.OFF,
    val psiphon: AetherPsiphon = AetherPsiphon.OFF,
    val scanMode: AetherScanMode = AetherScanMode.BALANCED,
    val ipVersion: AetherIpVersion = AetherIpVersion.V4,
    val endpoint: String? = null,
    val listenPort: Int = 10819,
    val exitCountry: String? = null,
    val handshakeVia: String? = null,
    val obfuscation: String? = null,
    val fragment: Boolean = false,
    val fragmentSize: String? = null,
    val fragmentDelay: String? = null,
    val ech: Boolean = false,
    val echDns: String? = null,
    val echDomain: String? = null,
    /** Optional inner hop for GOOL, MIM or WireGuard-over-MASQUE. */
    val innerEndpoint: String? = null,
    /** MASQUE SNI selected by a previous successful scan, if any. */
    val masqueSni: String? = null,
    val opener: String = "auto",
    val tlsFingerprint: String = "chrome",
    val nat64: String? = null,
    val dns: String? = null,
    val torBridges: String = "auto",
    val torBridgeLines: String? = null,
    val torRelays: String = "auto",
    val psiphonMode: String = "auto",
    val psiphonTactics: String = "auto",
    val psiphonCdnIps: String? = null,
    val psiphonCdnSni: String? = null,
    val psiphonCdnSets: String? = null,
    val psiphonRegion: String? = null,
    /** Native Aether rules: blocked destinations never leave the device. */
    val routeBlock: String = "",
    /** Native Aether rules: matching destinations bypass WARP through the protected underlay. */
    val routeDirect: String = "",
)
