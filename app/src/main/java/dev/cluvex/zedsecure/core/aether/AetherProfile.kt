package dev.cluvex.zedsecure.core.aether

/**
 * Minimal profile data needed to start an Aether core.
 * This is isolated from the main server/profile models so Stage 2 does not touch them.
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
)
