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
    val scanMode: AetherScanMode = AetherScanMode.FAST,
    val ipVersion: AetherIpVersion = AetherIpVersion.AUTO,
    val endpoint: String? = null,
    val privateKey: String? = null,
    val publicKey: String? = null,
    val listenPort: Int = 10819,
    val exitCountry: String? = null,
    val handshakeVia: String? = null,
    val obfuscation: String? = null,
    val fragment: Boolean = false,
    val ech: Boolean = false,
    /** Optional inner hop for GOOL (WARP-in-WARP) or MIM (MASQUE-in-MASQUE). */
    val innerEndpoint: String? = null,
    /** MASQUE SNI selected by a previous successful scan, if any. */
    val masqueSni: String? = null,
)
