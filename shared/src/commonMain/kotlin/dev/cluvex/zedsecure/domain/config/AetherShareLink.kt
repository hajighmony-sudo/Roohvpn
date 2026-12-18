package dev.cluvex.zedsecure.domain.config

data class AetherLinkInfo(
    val name: String,
    val protocol: String,
    val endpoint: String?,
    val address: String,
    val port: Int,
)

/** Small multiplatform aether:// codec used by profile persistence and the Android runtime. */
object AetherShareLink {
    private const val SCHEME = "aether://"

    fun isAetherLink(raw: String): Boolean {
        val text = raw.trim()
        return text.startsWith(SCHEME, ignoreCase = true) ||
            text.startsWith("aether:", ignoreCase = true)
    }

    fun parameter(raw: String, key: String): String? {
        val text = raw.trim()
        if (!isAetherLink(text)) return null
        val body = if (text.startsWith(SCHEME, ignoreCase = true)) text.substring(SCHEME.length)
        else text.substringAfter(':').removePrefix("//")
        val query = body.split("?", limit = 2).getOrNull(1).orEmpty()
        return parseQuery(query)[key.lowercase()]
    }

    fun inspect(raw: String): AetherLinkInfo? {
        val text = raw.trim()
        if (!isAetherLink(text)) return null
        val body = if (text.startsWith(SCHEME, ignoreCase = true)) text.substring(SCHEME.length)
        else text.substringAfter(':').removePrefix("//")
        val pieces = body.split("?", limit = 2)
        val authority = pieces.firstOrNull().orEmpty()
        val params = parseQuery(pieces.getOrNull(1).orEmpty())
        val at = authority.indexOf('@')
        val name = if (at >= 0) decode(authority.substring(0, at)).ifBlank { "Aether" } else "Aether"
        val authorityEndpoint = if (at >= 0) authority.substring(at + 1) else authority
        val endpoint = params["endpoint"] ?: params["server"] ?: params["host"]
            ?: authorityEndpoint.takeIf { ':' in it }
        val hostPort = endpoint?.let(::splitHostPort)
        val protocol = (params["protocol"] ?: params["proto"] ?: "wg").lowercase()
        return AetherLinkInfo(
            name = name,
            protocol = protocol,
            endpoint = endpoint,
            address = hostPort?.first ?: "aether",
            port = hostPort?.second ?: 0,
        )
    }

    fun build(
        name: String,
        protocol: String,
        transport: String,
        tor: String,
        psiphon: String,
        scan: String,
        ip: String,
        endpoint: String,
        innerEndpoint: String,
        listenPort: String,
        exitCountry: String,
        handshakeVia: String,
        obfuscation: String,
        masqueSni: String,
        fragment: Boolean,
        ech: Boolean,
        opener: String = "auto",
        tlsFingerprint: String = "chrome",
        nat64: String = "",
        dns: String = "",
        fragmentSize: String = "",
        fragmentDelay: String = "",
        echDns: String = "",
        echDomain: String = "",
        torBridges: String = "auto",
        torBridgeLines: String = "",
        torRelays: String = "auto",
        psiphonMode: String = "auto",
        psiphonTactics: String = "auto",
        psiphonCdnIps: String = "",
        psiphonCdnSni: String = "",
        psiphonCdnSets: String = "",
        psiphonRegion: String = "",
        routeBlock: String = "",
        routeDirect: String = "",
    ): String {
        val params = mutableListOf<Pair<String, String>>()
        params += "protocol" to protocol
        if (protocol in setOf("masque", "mim", "wg-over-masque")) params += "transport" to transport
        if (tor != "off") params += "tor" to tor
        if (psiphon != "off") params += "psiphon" to psiphon
        if (scan != "turbo") params += "scan" to scan
        if (ip != "auto") params += "ip" to ip
        endpoint.trim().takeIf { it.isNotEmpty() }?.let { params += "endpoint" to it }
        innerEndpoint.trim().takeIf { it.isNotEmpty() }?.let { params += "inner-endpoint" to it }
        listenPort.toIntOrNull()?.takeIf { it in 1024..65532 && it != 10819 }?.let {
            params += "port" to it.toString()
        }
        exitCountry.trim().takeIf { it.isNotEmpty() }?.let { params += "exit" to it }
        handshakeVia.trim().takeIf { it.isNotEmpty() }?.let { params += "handshake-via" to it }
        obfuscation.trim().takeIf { it.isNotEmpty() }?.let { params += "obfs" to it }
        masqueSni.trim().takeIf { it.isNotEmpty() }?.let { params += "masque-sni" to it }
        if (fragment) params += "fragment" to "1"
        if (ech) params += "ech" to "1"
        if (opener != "auto") params += "opener" to opener
        if (tlsFingerprint != "chrome") params += "fingerprint" to tlsFingerprint
        nat64.trim().takeIf { it.isNotEmpty() }?.let { params += "nat64" to it }
        dns.trim().takeIf { it.isNotEmpty() }?.let { params += "dns" to it }
        fragmentSize.trim().takeIf { it.isNotEmpty() }?.let { params += "fragment-size" to it }
        fragmentDelay.trim().takeIf { it.isNotEmpty() }?.let { params += "fragment-delay" to it }
        echDns.trim().takeIf { it.isNotEmpty() }?.let { params += "ech-dns" to it }
        echDomain.trim().takeIf { it.isNotEmpty() }?.let { params += "ech-domain" to it }
        if (tor != "off") {
            if (torBridges != "auto") params += "tor-bridges" to torBridges
            torBridgeLines.trim().takeIf { it.isNotEmpty() }?.let { params += "tor-bridge-lines" to it }
            if (torRelays != "auto") params += "tor-relays" to torRelays
        }
        if (psiphon != "off" || handshakeVia.isNotBlank()) {
            if (psiphonMode != "auto") params += "psiphon-mode" to psiphonMode
            if (psiphonTactics != "auto") params += "psiphon-tactics" to psiphonTactics
            psiphonCdnIps.trim().takeIf { it.isNotEmpty() }?.let { params += "psiphon-cdn-ips" to it }
            psiphonCdnSni.trim().takeIf { it.isNotEmpty() }?.let { params += "psiphon-cdn-sni" to it }
            psiphonCdnSets.trim().takeIf { it.isNotEmpty() }?.let { params += "psiphon-cdn-sets" to it }
            psiphonRegion.trim().takeIf { it.isNotEmpty() }?.let { params += "psiphon-region" to it }
        }
        routeBlock.trim().takeIf { it.isNotEmpty() }?.let { params += "route-block" to it }
        routeDirect.trim().takeIf { it.isNotEmpty() }?.let { params += "route-direct" to it }
        val prefix = name.trim().takeIf { it.isNotEmpty() && it != "Aether" }
            ?.let { encode(it) + "@" }.orEmpty()
        return SCHEME + prefix + "?" + params.joinToString("&") { (key, value) ->
            "$key=${encode(value)}"
        }
    }

    private fun parseQuery(query: String): Map<String, String> =
        query.split('&').mapNotNull { item ->
            val at = item.indexOf('=')
            if (at <= 0) null else decode(item.substring(0, at)).lowercase() to decode(item.substring(at + 1))
        }.toMap()

    private fun splitHostPort(value: String): Pair<String, Int>? {
        val text = value.trim()
        val colon = if (text.startsWith("[")) {
            val close = text.indexOf(']')
            if (close <= 1 || text.getOrNull(close + 1) != ':') return null
            close + 1
        } else {
            text.lastIndexOf(':')
        }
        if (colon <= 0 || colon >= text.lastIndex) return null
        val host = if (text.startsWith("[")) text.substring(1, colon - 1) else text.substring(0, colon)
        val port = text.substring(colon + 1).toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        return host to port
    }

    private fun encode(value: String): String = buildString {
        for (byte in value.encodeToByteArray()) {
            val n = byte.toInt() and 0xff
            val ch = n.toChar()
            if (ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch in "-._~") {
                append(ch)
            } else {
                append('%')
                append("0123456789ABCDEF"[n ushr 4])
                append("0123456789ABCDEF"[n and 15])
            }
        }
    }

    private fun decode(value: String): String {
        val bytes = mutableListOf<Byte>()
        var index = 0
        while (index < value.length) {
            if (value[index] == '%' && index + 2 < value.length) {
                val hi = value[index + 1].digitToIntOrNull(16)
                val lo = value[index + 2].digitToIntOrNull(16)
                if (hi != null && lo != null) {
                    bytes += ((hi shl 4) or lo).toByte()
                    index += 3
                    continue
                }
            }
            bytes += value[index].code.toByte()
            index++
        }
        return bytes.toByteArray().decodeToString(throwOnInvalidSequence = false)
    }
}
