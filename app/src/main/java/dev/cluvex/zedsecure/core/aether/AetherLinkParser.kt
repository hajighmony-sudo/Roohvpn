package dev.cluvex.zedsecure.core.aether

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Parses and builds aether:// share links.
 * Format roughly follows the conventions used by PattNG / Aether upstream:
 *
 *   aether://[remark@]host:port?protocol=wg&private-key=...&public-key=...&tor=off&psiphon=off&...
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

        val privateKey = params["private-key"] ?: params["priv"] ?: params["privateKey"]
        val publicKey = params["public-key"] ?: params["pub"] ?: params["publicKey"]
        val listenPort = (params["port"] ?: params["listen"] ?: params["bind"])
            ?.toIntOrNull()?.takeIf { it in 1024..65532 } ?: 10819

        val exitCountry = params["exit"] ?: params["exit-country"] ?: params["country"]
        val handshakeVia = params["handshake-via"] ?: params["handshake"]
        val obfuscation = params["obfs"] ?: params["obfuscation"]
        val fragment = params["fragment"]?.equals("true", true) == true || params["fragment"] == "1"
        val ech = params["ech"]?.equals("true", true) == true || params["ech"] == "1"
        val innerEndpoint = params["inner-endpoint"] ?: params["inner"]
        val masqueSni = params["masque-sni"] ?: params["sni"]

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
            privateKey = privateKey,
            publicKey = publicKey,
            listenPort = listenPort,
            exitCountry = exitCountry,
            handshakeVia = handshakeVia,
            obfuscation = obfuscation,
            fragment = fragment,
            ech = ech,
            innerEndpoint = innerEndpoint,
            masqueSni = masqueSni,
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

        profile.privateKey?.takeIf { it.isNotBlank() }?.let {
            params += "private-key=${encode(it)}"
        }
        profile.publicKey?.takeIf { it.isNotBlank() }?.let {
            params += "public-key=${encode(it)}"
        }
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
