package com.roohvpn.aether

/**
 * اتر هوشمند کامل — قرارداد سیاست برای libaether (الهام PattNG + ArasClient).
 */
object AetherSmartPolicy {

    enum class Protocol { WG, MASQUE, GOOL, MIM, WIW }
    enum class MasqueTransport { H2, H3, AUTO }
    enum class IpVersion { V4, V6, DUAL }
    enum class SniMode { DEFAULT, AUTO, MANUAL, CUSTOM }
    enum class DialModePreset { OFF, OOB_0, OOB_0_0, TTL_10, DECOY222_AUTO, CUSTOM }
    enum class Underlay { NONE, PSIPHON, TOR, PSIPHON_AROUND, TOR_AROUND }
    enum class Http3Opener { AUTO, STUN, QUIC_V2, OFF }

    data class ProfileHints(
        val protocol: Protocol = Protocol.MASQUE,
        val masqueTransport: MasqueTransport = MasqueTransport.AUTO,
        val ipVersion: IpVersion = IpVersion.DUAL,
        val sniMode: SniMode = SniMode.AUTO,
        val sniManual: String = "",
        val sniPool: List<String> = listOf("www.chess.com", "www.cloudflare.com", "www.microsoft.com"),
        val dialMode: DialModePreset = DialModePreset.OFF,
        val dialModeCustom: String = "",
        val underlay: Underlay = Underlay.NONE,
        val scanOnEmptyEndpoint: Boolean = true,
        val preferLastGoodEndpoint: Boolean = true,
        val autoRescanOnFail: Boolean = true,
        val exitNodeProfileId: String? = null,
        val http3Opener: Http3Opener = Http3Opener.AUTO,
        val fragmentation: Boolean = false,
        val echOnH2: Boolean = false,
        val keepaliveSeconds: Int = 30,
        val reconnectMax: Int = 3,
        val dataCheck: Boolean = true,
        val profileRetry: Boolean = true,
    )

    fun dialModeString(p: ProfileHints): String = when (p.dialMode) {
        DialModePreset.OFF -> ""
        DialModePreset.OOB_0 -> "oob.0"
        DialModePreset.OOB_0_0 -> "oob.0,0"
        DialModePreset.TTL_10 -> "ttl.10"
        DialModePreset.DECOY222_AUTO -> "Decoy222.auto"
        DialModePreset.CUSTOM -> p.dialModeCustom
    }

    fun fromGhostExtras(extras: Map<String, Any>, base: ProfileHints = ProfileHints()): ProfileHints {
        if (extras.isEmpty()) return base
        val intensity = (extras["ghost_intensity"] as? Number)?.toInt() ?: 0
        val level = (extras["ghost_level"] as? String)?.lowercase().orEmpty()
        val decoyCdn = extras["decoy_cdn_enabled"] == true || extras["hybrid_decoy"] == true
        val high = intensity >= 71 || level == "high"
        var protocol = base.protocol
        var dial = base.dialMode
        var sni = base.sniMode
        var underlay = base.underlay
        var frag = base.fragmentation

        when {
            high -> {
                if (protocol == Protocol.WG) protocol = Protocol.GOOL
                if (decoyCdn) dial = DialModePreset.DECOY222_AUTO
                sni = SniMode.AUTO
                frag = true
            }
            intensity >= 40 -> {
                if (protocol == Protocol.WG) protocol = Protocol.MASQUE
                if (decoyCdn) dial = DialModePreset.OOB_0_0
                sni = SniMode.AUTO
            }
            decoyCdn -> dial = DialModePreset.OOB_0
        }
        val dpiLevel = (extras["dpi_level"] as? String)?.lowercase()
        if (dpiLevel == "high" || dpiLevel == "extreme") {
            if (underlay == Underlay.NONE) underlay = Underlay.PSIPHON
            if (protocol == Protocol.WG) protocol = Protocol.MASQUE
            dial = DialModePreset.DECOY222_AUTO
        }
        return base.copy(
            protocol = protocol,
            dialMode = dial,
            sniMode = sni,
            underlay = underlay,
            fragmentation = frag || extras["enable_fragmentation"] == true,
            scanOnEmptyEndpoint = true,
            preferLastGoodEndpoint = true,
            autoRescanOnFail = true,
        )
    }

    fun smartConnectWeight(connectedOk: Boolean, latencyMs: Long?, protocol: Protocol, dpiLevel: String?): Long {
        if (!connectedOk) return Long.MAX_VALUE / 4
        var w = latencyMs ?: 5_000L
        if (dpiLevel == "high" || dpiLevel == "extreme") {
            w += when (protocol) {
                Protocol.WG -> 800L
                Protocol.MASQUE -> 100L
                Protocol.GOOL, Protocol.MIM -> 0L
                Protocol.WIW -> 50L
            }
        }
        return w
    }

    fun toEngineMap(h: ProfileHints): Map<String, Any> = mapOf(
        "aether_protocol" to h.protocol.name.lowercase(),
        "aether_masque_transport" to h.masqueTransport.name.lowercase(),
        "aether_ip_version" to h.ipVersion.name.lowercase(),
        "aether_sni_mode" to h.sniMode.name.lowercase(),
        "aether_sni_manual" to h.sniManual,
        "aether_sni_pool" to h.sniPool,
        "aether_dial_mode" to dialModeString(h),
        "aether_underlay" to h.underlay.name.lowercase(),
        "aether_scan_on_empty" to h.scanOnEmptyEndpoint,
        "aether_prefer_last_good" to h.preferLastGoodEndpoint,
        "aether_auto_rescan_on_fail" to h.autoRescanOnFail,
        "aether_exit_node" to (h.exitNodeProfileId ?: ""),
        "aether_http3_opener" to h.http3Opener.name.lowercase(),
        "aether_fragmentation" to h.fragmentation,
        "aether_ech_h2" to h.echOnH2,
        "aether_keepalive_s" to h.keepaliveSeconds,
        "aether_reconnect_max" to h.reconnectMax,
        "aether_data_check" to h.dataCheck,
        "aether_profile_retry" to h.profileRetry,
    )

    /** پیش‌فرض‌های کامل پروفایل اتر بدون GHOST */
    fun defaultFullProfile(): ProfileHints = ProfileHints(
        protocol = Protocol.MASQUE,
        masqueTransport = MasqueTransport.AUTO,
        ipVersion = IpVersion.DUAL,
        sniMode = SniMode.AUTO,
        dialMode = DialModePreset.OFF,
        underlay = Underlay.NONE,
        scanOnEmptyEndpoint = true,
        preferLastGoodEndpoint = true,
        autoRescanOnFail = true,
        http3Opener = Http3Opener.AUTO,
        dataCheck = true,
        profileRetry = true,
    )
}
