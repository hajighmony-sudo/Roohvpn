package com.roohvpn.ghost.integration

import android.util.Log
import com.roohvpn.ghost.global.GhostModManager

/**
 * Injects GHOST policy into outbound engine config (Xray / sing-box / Aether).
 */
object GhostEngineInterceptor {
    private const val TAG = "GhostEngine"

    fun interceptOutbound(tag: String): Map<String, Any> {
        if (!GhostModManager.shouldApplyAntiDpi()) {
            return emptyMap()
        }
        val hints = GhostModManager.getEngineHints()
        val cfg = GhostModManager.getConfig()
        val m = cfg.manual

        val extras = linkedMapOf<String, Any>(
            "ghost_enabled" to true,
            "ghost_tag" to tag,
            "ghost_intensity" to hints.intensity,
            "ghost_level" to hints.level,
            "force_reality" to hints.forceReality,
            "force_utls" to hints.forceUtls,
            "utls_fingerprint" to hints.utlsFingerprint,
            "enable_vision" to hints.enableVision,
            "enable_fragmentation" to hints.enableFragmentation,
            "iranian_morph" to hints.enableIranianMorph,
            "morph_percentage" to hints.morphPercentage,
            "decoy_traffic" to hints.enableDecoy,
            "covert_channel" to hints.enableCovertChannel,
            "ephemeral_tunnels" to hints.ephemeralTunnels,
            "max_ephemeral" to hints.maxEphemeral,
            "double_hop" to hints.doubleHop,
            // v2.1 decoy
            "decoy_cdn_enabled" to m.decoyCdnEnabled,
            "decoy_cdn_mode" to m.decoyCdnMode,
            "decoy_cdn_address" to m.decoyCdnAddress,
            "decoy_cdn_server_name" to m.decoyCdnServerName,
            "iranian_decoy_enabled" to m.iranianDecoyEnabled,
            "iranian_decoy_apps" to m.iranianDecoyApps,
            "iranian_decoy_percentage" to m.iranianDecoyPercentage,
            "iranian_decoy_depth" to m.iranianDecoyDepth,
            "hybrid_decoy" to m.hybridDecoy,
            // v2.2 perf
            "zero_copy_enabled" to m.zeroCopyEnabled,
            "zero_copy_level" to m.zeroCopyLevel,
            "fq_codel_enabled" to m.fqCodelEnabled,
            "fq_codel_mode" to m.fqCodelMode,
            "tcp_nodelay" to m.tcpNodelay,
            "udp_batch_io" to m.udpBatchIo,
            "max_backlog_ms" to m.maxBacklogMs,
            "drop_policy" to m.dropPolicy,
        )
        Log.i(TAG, "outbound hints for $tag level=${hints.level} intensity=${hints.intensity}")
        return extras
    }
}
