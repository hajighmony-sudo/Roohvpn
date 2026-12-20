package com.roohvpn.ghost.core

import com.roohvpn.ghost.connect.GhostConnectInterceptor.ConnectionPlan

/**
 * Compatibility/reporting bridge for all VPN engines.
 *
 * This class only creates session metadata. It is not a packet hook and it must
 * never claim CONFIGURED merely because a key exists in a map. The final status
 * of config-backed features comes from GhostCoreAdapterCatalog after the actual
 * engine profile has been built.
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
        UNKNOWN,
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
            "ghost_apply_kernel_assist" to false,
            "ghost_morph_percentage" to 0,
            "ghost_enable_decoy" to false,
            "ghost_enable_covert" to false,
            "ghost_spawn_ephemeral" to false,
        )
        common.putAll(plan.engineExtras.filterKeys { key ->
            key !in UNSUPPORTED_GENERIC_FLAGS
        })
        common.putAll(baseExtras.filterKeys { key ->
            key !in UNSUPPORTED_GENERIC_FLAGS
        })

        val activeTlsKeys = listOf("force_utls", "enable_fragmentation").filter { key ->
            common[key] == true
        }

        return when (engine) {
            EngineKind.XRAY, EngineKind.SNI_SPOOF -> {
                common to if (activeTlsKeys.isEmpty()) {
                    ApplyReport(
                        engine,
                        ApplyLevel.LIFECYCLE_ONLY,
                        listOf("ghost_active", "ghost_intensity", "ghost_level"),
                        "Session metadata only; final Xray settings must be verified in the generated config.",
                    )
                } else {
                    ApplyReport(
                        engine,
                        ApplyLevel.CONDITIONAL,
                        activeTlsKeys,
                        "TLS options requested; actual support depends on the selected outbound and generated config.",
                    )
                }
            }

            EngineKind.SING_BOX -> {
                common to if (activeTlsKeys.isEmpty()) {
                    ApplyReport(
                        engine,
                        ApplyLevel.LIFECYCLE_ONLY,
                        listOf("ghost_active", "ghost_intensity", "ghost_level"),
                        "Session metadata only; QUIC and non-TLS outbounds are not covered by this adapter.",
                    )
                } else {
                    ApplyReport(
                        engine,
                        ApplyLevel.CONDITIONAL,
                        activeTlsKeys,
                        "TLS options requested; final support depends on the sing-box outbound and generated JSON.",
                    )
                }
            }

            EngineKind.AETHER, EngineKind.AETHER_SMART -> {
                val aetherKeys = listOf("force_utls", "enable_fragmentation").filter { key ->
                    common[key] == true
                }
                common to if (aetherKeys.isEmpty()) {
                    ApplyReport(
                        engine,
                        ApplyLevel.LIFECYCLE_ONLY,
                        listOf("ghost_active", "ghost_intensity", "ghost_level"),
                        "Session metadata only; Aether TLS features are restricted to compatible MASQUE profiles.",
                    )
                } else {
                    ApplyReport(
                        engine,
                        ApplyLevel.CONDITIONAL,
                        aetherKeys,
                        "AetherGhostAdapter must confirm the final profile; MASQUE/H2 and supported fingerprint presets only.",
                    )
                }
            }

            EngineKind.CROSS_CHAIN -> {
                common["ghost_delegated_per_member"] = true
                common to ApplyReport(
                    engine,
                    ApplyLevel.DELEGATED,
                    listOf("per_member"),
                    "Each chain member is evaluated independently by its own adapter.",
                )
            }

            EngineKind.WIREGUARD, EngineKind.AMNEZIA_WG,
            EngineKind.OPENCONNECT, EngineKind.PSIPHON, EngineKind.TOR,
            EngineKind.SSH, EngineKind.DNS_TUNNEL, EngineKind.MASTER_DNS -> {
                common to ApplyReport(
                    engine,
                    ApplyLevel.LIFECYCLE_ONLY,
                    listOf("ghost_active", "ghost_intensity", "ghost_level"),
                    "Session lifecycle and metadata only; no generic packet, queue or kernel operation is applied.",
                )
            }

            EngineKind.IKEV2 -> {
                common to ApplyReport(
                    engine,
                    ApplyLevel.NOT_SUPPORTED,
                    emptyList(),
                    "System IKEv2 is outside this app's VpnService adapter path.",
                )
            }

            EngineKind.HYSTERIA2, EngineKind.TUIC, EngineKind.NAIVE -> {
                common to ApplyReport(
                    engine,
                    ApplyLevel.NOT_SUPPORTED,
                    emptyList(),
                    "No standalone GHOST adapter exists for this protocol. A sing-box outbound is assessed only inside its generated sing-box config.",
                )
            }

            EngineKind.UNKNOWN -> {
                common to ApplyReport(
                    engine,
                    ApplyLevel.UNKNOWN,
                    emptyList(),
                    "Unknown engine; no capability is inferred.",
                )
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

    private val UNSUPPORTED_GENERIC_FLAGS = setOf(
        "ghost_apply_kernel_assist",
        "ghost_morph_percentage",
        "ghost_enable_decoy",
        "ghost_enable_covert",
        "ghost_spawn_ephemeral",
        "enable_fake_packets",
        "enable_desynchronization",
        "iranian_morph",
        "morph_percentage",
        "decoy_traffic",
        "covert_channel",
        "ephemeral_tunnels",
        "max_ephemeral",
        "double_hop",
        "zero_copy_enabled",
        "zero_copy_level",
        "fq_codel_enabled",
        "udp_batch_io",
        "tcp_nodelay",
    )
}
