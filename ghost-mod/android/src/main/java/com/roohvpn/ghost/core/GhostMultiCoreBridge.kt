package com.roohvpn.ghost.core

import com.roohvpn.ghost.connect.GhostConnectInterceptor.ConnectionPlan

/**
 * Single entry: apply GHOST ConnectionPlan to whatever engine is about to start.
 * Every core is handled — full adapter, delegated, lifecycle-only, or not supported.
 */
object GhostMultiCoreBridge {

    enum class EngineKind {
        XRAY,
        SNI_SPOOF,
        SING_BOX,
        AETHER,
        AETHER_SMART,
        CROSS_CHAIN,
        WIREGUARD,
        AMNEZIA_WG,
        OPENCONNECT,
        PSIPHON,
        TOR,
        SSH,
        DNS_TUNNEL,
        MASTER_DNS,
        IKEV2,
        HYSTERIA2,
        TUIC,
        NAIVE,
        UNKNOWN,
    }

    enum class ApplyLevel {
        CONFIGURED,
        CONDITIONAL,
        LIFECYCLE_ONLY,
        DELEGATED,
        NOT_SUPPORTED,
        SKIPPED_GHOST_OFF,
    }

    data class ApplyReport(
        val engine: EngineKind,
        val level: ApplyLevel,
        val appliedKeys: List<String> = emptyList(),
        val notes: String = "",
    )

    fun apply(
        engine: EngineKind,
        plan: ConnectionPlan,
        baseExtras: Map<String, Any> = emptyMap(),
    ): Pair<Map<String, Any>, ApplyReport> {
        if (!plan.ghostActive) {
            return baseExtras to ApplyReport(engine, ApplyLevel.SKIPPED_GHOST_OFF)
        }

        val common = linkedMapOf<String, Any>(
            "ghost_active" to true,
            "ghost_intensity" to plan.intensity,
            "ghost_level" to plan.level,
            "ghost_apply_kernel_assist" to plan.applyKernelAssist,
            "ghost_morph_percentage" to plan.morphPercentage,
            "ghost_enable_decoy" to plan.enableDecoy,
            "ghost_enable_covert" to plan.enableCovert,
            "ghost_spawn_ephemeral" to plan.spawnEphemeral,
        )
        common.putAll(plan.engineExtras)
        common.putAll(baseExtras)

        return when (engine) {
            EngineKind.XRAY, EngineKind.SNI_SPOOF, EngineKind.HYSTERIA2 -> {
                val keys = listOf(
                    "force_reality", "force_utls", "utls_fingerprint",
                    "enable_fragmentation", "enable_vision",
                ).filter { common.containsKey(it) }
                common to ApplyReport(engine, ApplyLevel.CONFIGURED, keys, "TLS/Xray-path adapter")
            }
            EngineKind.SING_BOX, EngineKind.TUIC, EngineKind.NAIVE -> {
                val keys = listOf("force_utls", "utls_fingerprint", "enable_fragmentation")
                    .filter { common.containsKey(it) }
                common to ApplyReport(
                    engine,
                    if (keys.isEmpty()) ApplyLevel.CONDITIONAL else ApplyLevel.CONFIGURED,
                    keys,
                    "TLS outbound only; QUIC-native paths conditional",
                )
            }
            EngineKind.AETHER, EngineKind.AETHER_SMART -> {
                val keys = mutableListOf("ghost_intensity", "ghost_level")
                if (common["force_utls"] == true) keys += "utls_fingerprint"
                if (common["enable_fragmentation"] == true) keys += "prefer_masque_h2"
                common["aether_ghost_bridge"] = true
                common["prefer_masque_h2"] = plan.intensity >= 40
                common to ApplyReport(engine, ApplyLevel.CONFIGURED, keys, "Aether/MASQUE + Smart policy")
            }
            EngineKind.CROSS_CHAIN -> {
                common["ghost_delegated_per_member"] = true
                common to ApplyReport(engine, ApplyLevel.DELEGATED, listOf("per_member"), "Each leg uses its own adapter")
            }
            EngineKind.WIREGUARD, EngineKind.AMNEZIA_WG -> {
                val keys = listOf("zero_copy_level", "udp_batch_io", "max_backlog_ms")
                    .filter { common.containsKey(it) }
                common to ApplyReport(engine, ApplyLevel.LIFECYCLE_ONLY, keys, "UDP perf hints only")
            }
            EngineKind.OPENCONNECT, EngineKind.PSIPHON, EngineKind.TOR,
            EngineKind.SSH, EngineKind.DNS_TUNNEL, EngineKind.MASTER_DNS -> {
                common to ApplyReport(engine, ApplyLevel.LIFECYCLE_ONLY, listOf("ghost_intensity"), "Session lifecycle + meta")
            }
            EngineKind.IKEV2 -> {
                common to ApplyReport(engine, ApplyLevel.NOT_SUPPORTED, emptyList(), "System IKEv2 outside app VpnService control")
            }
            EngineKind.UNKNOWN -> {
                common to ApplyReport(engine, ApplyLevel.LIFECYCLE_ONLY, listOf("ghost_intensity"), "Unknown engine — meta only")
            }
        }
    }

    fun parseEngineLabel(label: String?): EngineKind {
        val s = label.orEmpty().lowercase()
        return when {
            "aether" in s && "smart" in s -> EngineKind.AETHER_SMART
            "aether" in s -> EngineKind.AETHER
            "sni" in s && "spoof" in s -> EngineKind.SNI_SPOOF
            "sing" in s || "singbox" in s -> EngineKind.SING_BOX
            "xray" in s || "vless" in s || "vmess" in s || "trojan" in s -> EngineKind.XRAY
            "cross" in s || "chain" in s -> EngineKind.CROSS_CHAIN
            "amnezia" in s -> EngineKind.AMNEZIA_WG
            "wireguard" in s || s == "wg" -> EngineKind.WIREGUARD
            "openconnect" in s || "oc" == s -> EngineKind.OPENCONNECT
            "psiphon" in s -> EngineKind.PSIPHON
            "tor" in s -> EngineKind.TOR
            "ssh" in s -> EngineKind.SSH
            "masterdns" in s || "master_dns" in s -> EngineKind.MASTER_DNS
            "dns" in s -> EngineKind.DNS_TUNNEL
            "ikev2" in s || "ike" in s -> EngineKind.IKEV2
            "hysteria" in s -> EngineKind.HYSTERIA2
            "tuic" in s -> EngineKind.TUIC
            "naive" in s -> EngineKind.NAIVE
            else -> EngineKind.UNKNOWN
        }
    }
}
