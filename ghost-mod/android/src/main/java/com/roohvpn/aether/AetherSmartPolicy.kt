package com.roohvpn.aether

/** سیاست سازگاری برای پل legacy اتر؛ تصمیم‌های اصلی با پروفایل واقعی هسته‌اند. */
object AetherSmartPolicy {

    enum class Protocol { WG, MASQUE, GOOL, MIM, WIW }
    enum class MasqueTransport { H2, H3, AUTO }
    enum class IpVersion { V4, V6, DUAL }
    enum class SniMode { DEFAULT, AUTO, MANUAL, CUSTOM }
    enum class DialModePreset { OFF, OOB_0, OOB_0_0, TTL_10, DECOY222_AUTO, CUSTOM }
    enum class Underlay { NONE, PSIPHON, TOR, PSIPHON_AROUND, TOR_AROUND }

    data class ProfileHints(
        val protocol: Protocol = Protocol.MASQUE,
        val masqueTransport: MasqueTransport = MasqueTransport.AUTO,
        val ipVersion: IpVersion = IpVersion.DUAL,
        val sniMode: SniMode = SniMode.AUTO,
        val sniManual: String = "",
        val dialMode: DialModePreset = DialModePreset.OFF,
        val dialModeCustom: String = "",
        val underlay: Underlay = Underlay.NONE,
        val scanOnEmptyEndpoint: Boolean = true,
        val preferLastGoodEndpoint: Boolean = true,
        val exitNodeProfileId: String? = null,
        val http3Opener: String = "auto",
        val fragmentation: Boolean = false,
        val echOnH2: Boolean = false,
        val keepaliveSec: Int = 25,
        val reconnect: Boolean = true,
        val dataCheck: Boolean = true,
    )

    fun dialModeString(p: ProfileHints): String = when (p.dialMode) {
        DialModePreset.OFF -> ""
        DialModePreset.OOB_0 -> "oob.0"
        DialModePreset.OOB_0_0 -> "oob.0,0"
        DialModePreset.TTL_10 -> "ttl.10"
        DialModePreset.DECOY222_AUTO -> "Decoy222.auto"
        DialModePreset.CUSTOM -> p.dialModeCustom
    }

    /**
     * Legacy bridge behavior: only pass through an explicit fragmentation request
     * for a MASQUE profile. Intensity and network symptoms must not silently change
     * protocol, SNI, dial mode, DNS, underlay or multi-hop settings.
     *
     * The production Aether path uses AetherGhostAdapter in StartPlanner and the
     * generated profile is subsequently inspected by GhostCoreAdapterCatalog.
     */
    fun fromGhostExtras(
        extras: Map<String, Any>,
        base: ProfileHints = ProfileHints(),
    ): ProfileHints {
        val requestsFragmentation =
            extras["enable_fragmentation"] == true ||
                extras["aether_fragmentation"] == true

        val canFragment = base.protocol == Protocol.MASQUE
        val fragmentation = base.fragmentation || (requestsFragmentation && canFragment)

        return base.copy(
            masqueTransport = if (fragmentation && canFragment) MasqueTransport.H2 else base.masqueTransport,
            fragmentation = fragmentation,
        )
    }

    fun toEngineMap(h: ProfileHints): Map<String, Any> = mapOf(
        "aether_protocol" to h.protocol.name.lowercase(),
        "aether_masque_transport" to h.masqueTransport.name.lowercase(),
        "aether_ip_version" to h.ipVersion.name.lowercase(),
        "aether_sni_mode" to h.sniMode.name.lowercase(),
        "aether_sni_manual" to h.sniManual,
        "aether_dial_mode" to dialModeString(h),
        "aether_underlay" to h.underlay.name.lowercase(),
        "aether_scan_on_empty" to h.scanOnEmptyEndpoint,
        "aether_prefer_last_good" to h.preferLastGoodEndpoint,
        "aether_exit_node" to (h.exitNodeProfileId ?: ""),
        "aether_http3_opener" to h.http3Opener,
        "aether_fragmentation" to h.fragmentation,
        "aether_ech_h2" to h.echOnH2,
        "aether_keepalive_sec" to h.keepaliveSec,
        "aether_reconnect" to h.reconnect,
        "aether_data_check" to h.dataCheck,
    )
}
