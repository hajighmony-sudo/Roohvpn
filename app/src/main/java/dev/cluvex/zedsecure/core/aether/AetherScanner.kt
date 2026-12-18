package dev.cluvex.zedsecure.core.aether

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AetherScanResult(
    val endpoint: AetherEndpoint,
    val innerHop: AetherEndpoint? = null,
    val masqueSni: String? = null,
)

object AetherScanner {
    private const val SCAN_TIMEOUT_MS = 8 * 60_000L

    private val masqueGateway = Regex("""selected MASQUE gateway (\S+)""")
    private val wireguardEndpoint = Regex("""selected WireGuard endpoint (\S+)""")
    private val goolHops = Regex("""using cloudflare edge (\S+) \(outer\) and (\S+) \(inner\)""")
    private val mimHops = Regex("""masque-in-masque ready: (\S+) \(outer\) and (\S+) \(inner\)""")
    private val goolOverMasqueReady = Regex("""gool ready: masque (\S+) carries wireguard (\S+)""")
    private val exitAccepted = Regex("""exit location \S+ accepted""")
    private val exitRejected = Regex("""exit location \S+ rejected""")
    private val masqueSniMove = Regex("""the scan reached gateways only with the server name ([^\s;]+); switching to it""")

    suspend fun scan(
        context: Context,
        profile: AetherProfile,
        onOutput: (String) -> Unit = {},
    ): AetherScanResult? {
        var movedSni: String? = null
        var pending: AetherScanResult? = null
        val exitRuled = !profile.exitCountry.isNullOrBlank() || !profile.handshakeVia.isNullOrBlank()
        // Reserve a real high port: reverse Tor/Psiphon scans bind extra listeners beside the core.
        val scanPort = withContext(Dispatchers.IO) { AetherCoreManager.allocateListenPort() }
        return AetherCoreManager.runUntil(
            context = context,
            arguments = AetherCoreManager.buildArguments(profile, scan = true, listenPort = scanPort),
            timeoutMs = SCAN_TIMEOUT_MS,
            torBridgeLines = profile.torBridgeLines.takeIf { profile.torBridges == "own" },
            onOutput = onOutput,
            match = { line ->
                masqueSniMove.find(line)?.let { movedSni = it.groupValues[1] }
                val found = parse(profile.protocol, line)?.copy(masqueSni = movedSni)
                when {
                    !exitRuled || profile.protocol == AetherProtocol.MIM || profile.protocol == AetherProtocol.WG_OVER_MASQUE -> found
                    found != null -> {
                        pending = found
                        null
                    }
                    exitAccepted.containsMatchIn(line) -> pending.also { pending = null }
                    exitRejected.containsMatchIn(line) -> {
                        pending = null
                        null
                    }
                    else -> null
                }
            },
        )
    }

    fun parse(protocol: AetherProtocol, line: String): AetherScanResult? {
        return when (protocol) {
            AetherProtocol.WG -> endpoint(wireguardEndpoint, line)
            AetherProtocol.MASQUE -> endpoint(masqueGateway, line)
            AetherProtocol.GOOL -> hops(goolHops, line)
            AetherProtocol.MIM -> hops(mimHops, line)
            AetherProtocol.WG_OVER_MASQUE -> {
                val match = goolOverMasqueReady.find(line) ?: return null
                // The inner WireGuard peer belongs to the profile; scanning selects only the
                // outer MASQUE gateway, and route selection keeps the configured inner peer.
                val outer = AetherEndpoint.parse(match.groupValues[1]) ?: return null
                AetherScanResult(outer)
            }
        }
    }

    private fun endpoint(regex: Regex, line: String): AetherScanResult? =
        regex.find(line)?.groupValues?.getOrNull(1)?.let(AetherEndpoint::parse)?.let(::AetherScanResult)

    private fun hops(regex: Regex, line: String): AetherScanResult? {
        val match = regex.find(line) ?: return null
        val outer = AetherEndpoint.parse(match.groupValues[1]) ?: return null
        val inner = AetherEndpoint.parse(match.groupValues[2]) ?: return null
        return AetherScanResult(outer, inner)
    }
}
