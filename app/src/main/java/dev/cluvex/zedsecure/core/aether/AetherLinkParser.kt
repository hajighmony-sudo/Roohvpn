package dev.cluvex.zedsecure.core.aether

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Parses and builds aether:// share links.
 * Format roughly follows the conventions used by PattNG / Aether upstream:
 *
 *   aether://[remark@]host:port?protocol=wg&tor=off&psiphon=off&...
 *
 * or a more compact form with query parameters only.
 *
 * This module is intentionally self-contained and does not touch the main
 * Server / Profile models of the app.
 */
object AetherLinkParser {

    private const val SCHEME = "aether://"

    /**
     * Try to parse an aether:// link (or a plain query-style string) into an [AetherProfile].
     * Returns null if the string is not recognised as Aether.
     */
    fun parse(raw: String): AetherProfile? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        // Accept both "aether://..." and bare query strings that look like Aether
        val withoutScheme = when {
            text.startsWith(SCHEME, ignoreCase = true) -> text.substring(SCHEME.length)
            text.startsWith("aether:", ignoreCase = true) -> text.substringAfter(":")
            else -> text
        }

        // Split remark@host:port?query
        val (authority, queryPart) = withoutScheme.split("?", limit = 2).let {
            it[0] to it.getOrNull(1).orEmpty()
        }

        var remark = "Aether"
        var endpoint: String? = null

        if (authority.isNotBlank()) {
            val at = authority.indexOf('@')
            if (at >= 0) {
                remark = decode(authority.substring(0, at)).ifBlank { "Aether" }
                endpoint = authority.substring(at + 1).takeIf { it.isNotBlank() }
            } else {
                // Could be just host:port or just a remark-like token
                if (authority.contains(":") || authority.contains(".")) {
                    endpoint = authority
                } else {
                    remark = decode(authority).ifBlank { "Aether" }
                }
            }
        }

        val params = parseQuery(queryPart)

        val protocol = AetherProtocol.fromString(params["protocol"] ?: params["proto"])
        val transport = AetherTransport.fromString(params["transport"] ?: params["h"] ?: params["http"])
        val tor = AetherTor.fromString(params["tor"])
        val psiphon = AetherPsiphon.fromString(params["psiphon"] ?: params["psi"])
        val scanMode = AetherScanMode.fromString(params["scan"] ?: params["scan-mode"])
        val ipVersion = AetherIpVersion.fromString(params["ip"] ?: params["ip-version"])

        val listenPort = (params["port"] ?: params["listen"] ?: params["bind"])
            ?.toIntOrNull()?.takeIf { it in 1024..65532 } ?: 10819

        val exitCountry = params["exit"] ?: params["exit-country"] ?: params["country"]
        val handshakeVia = params["handshake-via"] ?: params["handshake"]
        val obfuscation = params["obfs"] ?: params["obfuscation"]
        val fragment = params["fragment"]?.equals("true", true) == true || params["fragment"] == "1"
        val ech = params["ech"]?.equals("true", true) == true || params["ech"] == "1"
        val innerEndpoint = params["inner-endpoint"] ?: params["inner"]
        val masqueSni = params["masque-sni"] ?: params["sni"]
        val opener = params["opener"] ?: "auto"
        val tlsFingerprint = params["fingerprint"] ?: "chrome"
        val nat64 = params["nat64"]
        val dns = params["dns"]
        val fragmentSize = params["fragment-size"]
        val fragmentDelay = params["fragment-delay"]
        val echDns = params["ech-dns"]
        val echDomain = params["ech-domain"]
        val torBridges = params["tor-bridges"] ?: "auto"
        val torBridgeLines = params["tor-bridge-lines"]
        val torRelays = params["tor-relays"] ?: "auto"
        val psiphonMode = params["psiphon-mode"] ?: "auto"
        val psiphonTactics = params["psiphon-tactics"] ?: "auto"
        val psiphonCdnIps = params["psiphon-cdn-ips"]
        val psiphonCdnSni = params["psiphon-cdn-sni"]
        val psiphonCdnSets = params["psiphon-cdn-sets"]
        val psiphonRegion = params["psiphon-region"]
        val routeBlock = params["route-block"] ?: params["block"] ?: ""
        val routeDirect = params["route-direct"] ?: params["direct"] ?: ""

        // Endpoint can also come from query
        if (endpoint.isNullOrBlank()) {
            endpoint = params["endpoint"] ?: params["server"] ?: params["host"]
        }

        return AetherProfile(
            remark = remark,
            protocol = protocol,
            transport = transport,
            tor = tor,
            psiphon = psiphon,
            scanMode = scanMode,
            ipVersion = ipVersion,
            endpoint = endpoint,
            listenPort = listenPort,
            exitCountry = exitCountry,
            handshakeVia = handshakeVia,
            obfuscation = obfuscation,
            fragment = fragment,
            ech = ech,
            innerEndpoint = innerEndpoint,
            masqueSni = masqueSni,
            opener = opener,
            tlsFingerprint = tlsFingerprint,
            nat64 = nat64,
            dns = dns,
            fragmentSize = fragmentSize,
            fragmentDelay = fragmentDelay,
            echDns = echDns,
            echDomain = echDomain,
            torBridges = torBridges,
            torBridgeLines = torBridgeLines,
            torRelays = torRelays,
            psiphonMode = psiphonMode,
            psiphonTactics = psiphonTactics,
            psiphonCdnIps = psiphonCdnIps,
            psiphonCdnSni = psiphonCdnSni,
            psiphonCdnSets = psiphonCdnSets,
            psiphonRegion = psiphonRegion,
            routeBlock = routeBlock,
            routeDirect = routeDirect,
        )
    }

    /**
     * Build an aether:// share link from a profile.
     */
    fun toShareLink(profile: AetherProfile): String {
        val params = mutableListOf<String>()

        params += "protocol=${profile.protocol.value}"
        if (profile.protocol.overMasque) {
            params += "transport=${profile.transport.value}"
        }
        if (profile.tor != AetherTor.OFF) params += "tor=${profile.tor.value}"
        if (profile.psiphon != AetherPsiphon.OFF) params += "psiphon=${profile.psiphon.value}"
        if (profile.scanMode != AetherScanMode.FAST) params += "scan=${profile.scanMode.value}"
        if (profile.ipVersion != AetherIpVersion.AUTO) params += "ip=${profile.ipVersion.value}"

        if (profile.listenPort != 10819) params += "port=${profile.listenPort}"
        profile.exitCountry?.takeIf { it.isNotBlank() }?.let {
            params += "exit=${encode(it)}"
        }
        profile.handshakeVia?.takeIf { it.isNotBlank() }?.let {
            params += "handshake-via=${encode(it)}"
        }
        profile.obfuscation?.takeIf { it.isNotBlank() }?.let {
            params += "obfs=${encode(it)}"
        }
        if (profile.fragment) params += "fragment=1"
        if (profile.ech) params += "ech=1"
        profile.opener.takeIf { it != "auto" }?.let { params += "opener=${encode(it)}" }
        profile.tlsFingerprint.takeIf { it != "chrome" }?.let { params += "fingerprint=${encode(it)}" }
        profile.nat64?.takeIf { it.isNotBlank() }?.let { params += "nat64=${encode(it)}" }
        profile.dns?.takeIf { it.isNotBlank() }?.let { params += "dns=${encode(it)}" }
        profile.fragmentSize?.takeIf { it.isNotBlank() }?.let { params += "fragment-size=${encode(it)}" }
        profile.fragmentDelay?.takeIf { it.isNotBlank() }?.let { params += "fragment-delay=${encode(it)}" }
        profile.echDns?.takeIf { it.isNotBlank() }?.let { params += "ech-dns=${encode(it)}" }
        profile.echDomain?.takeIf { it.isNotBlank() }?.let { params += "ech-domain=${encode(it)}" }
        if (profile.tor != AetherTor.OFF) {
            profile.torBridges.takeIf { it != "auto" }?.let { params += "tor-bridges=${encode(it)}" }
            profile.torBridgeLines?.takeIf { it.isNotBlank() }?.let { params += "tor-bridge-lines=${encode(it)}" }
            profile.torRelays.takeIf { it != "auto" }?.let { params += "tor-relays=${encode(it)}" }
        }
        if (profile.psiphon != AetherPsiphon.OFF || profile.handshakeVia != null) {
            profile.psiphonMode.takeIf { it != "auto" }?.let { params += "psiphon-mode=${encode(it)}" }
            profile.psiphonTactics.takeIf { it != "auto" }?.let { params += "psiphon-tactics=${encode(it)}" }
            profile.psiphonCdnIps?.takeIf { it.isNotBlank() }?.let { params += "psiphon-cdn-ips=${encode(it)}" }
            profile.psiphonCdnSni?.takeIf { it.isNotBlank() }?.let { params += "psiphon-cdn-sni=${encode(it)}" }
            profile.psiphonCdnSets?.takeIf { it.isNotBlank() }?.let { params += "psiphon-cdn-sets=${encode(it)}" }
            profile.psiphonRegion?.takeIf { it.isNotBlank() }?.let { params += "psiphon-region=${encode(it)}" }
        }
        profile.routeBlock.trim().takeIf { it.isNotEmpty() }?.let { params += "route-block=${encode(it)}" }
        profile.routeDirect.trim().takeIf { it.isNotEmpty() }?.let { params += "route-direct=${encode(it)}" }

        profile.endpoint?.takeIf { it.isNotBlank() }?.let {
            params += "endpoint=${encode(it)}"
        }
        profile.masqueSni?.takeIf { it.isNotBlank() }?.let {
            params += "masque-sni=${encode(it)}"
        }
        profile.innerEndpoint?.takeIf { it.isNotBlank() }?.let {
            params += "inner-endpoint=${encode(it)}"
        }

        val authority = buildString {
            if (profile.remark.isNotBlank() && profile.remark != "Aether") {
                append(encode(profile.remark))
                append('@')
            }
            // Prefer putting endpoint in the authority when it looks like host:port
            val ep = profile.endpoint
            if (!ep.isNullOrBlank() && (ep.contains(":") || ep.contains("."))) {
                append(ep)
            }
        }

        return buildString {
            append(SCHEME)
            if (authority.isNotBlank()) append(authority)
            if (params.isNotEmpty()) {
                append('?')
                append(params.joinToString("&"))
            }
        }
    }

    /** Quick check whether a string looks like an Aether link. */
    fun isAetherLink(raw: String): Boolean {
        val t = raw.trim()
        return t.startsWith(SCHEME, ignoreCase = true) ||
            t.startsWith("aether:", ignoreCase = true) ||
            (t.contains("protocol=") && (t.contains("wg") || t.contains("masque") || t.contains("gool") || t.contains("mim")))
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split("&")
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null
                else {
                    val key = decode(part.substring(0, idx)).lowercase()
                    val value = decode(part.substring(idx + 1))
                    key to value
                }
            }
            .toMap()
    }

    private fun encode(s: String): String =
        URLEncoder.encode(s, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun decode(s: String): String =
        try {
            URLDecoder.decode(s, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            s
        }
}
