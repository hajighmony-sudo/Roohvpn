package com.roohvpn.ghost.integration

import android.util.Log
import com.roohvpn.ghost.global.GhostModManager

/**
 * Builds compatibility metadata for the connect pipeline.
 *
 * The actual Xray, sing-box and Aether changes are made by their dedicated config adapters.
 * This map is not a native packet hook; unsupported features are intentionally not advertised.
 */
object GhostEngineInterceptor {
    private const val TAG = "GhostEngine"

    fun interceptOutbound(tag: String): Map<String, Any> {
        if (!GhostModManager.shouldApplyAntiDpi()) return emptyMap()

        val hints = GhostModManager.getEngineHints()
        val extras = linkedMapOf<String, Any>(
            "ghost_enabled" to true,
            "ghost_tag" to tag,
            "ghost_intensity" to hints.intensity,
            "ghost_level" to hints.level,
            "force_utls" to hints.forceUtls,
            "utls_fingerprint" to hints.utlsFingerprint,
            "enable_fragmentation" to hints.enableFragmentation,
            // Reality/Vision remain properties of the imported profile, not forced rewrites.
            "force_reality" to false,
            "enable_vision" to false,
            // Fake packets, Desync, Decoy, Morphing, Covert, ephemeral tunnels and kernel
            // queue/zero-copy operations have no connected generic runtime implementation.
            "enable_fake_packets" to false,
            "enable_desynchronization" to false,
            "iranian_morph" to false,
            "morph_percentage" to 0,
            "decoy_traffic" to false,
            "covert_channel" to false,
            "ephemeral_tunnels" to false,
            "max_ephemeral" to 0,
            "double_hop" to false,
            "zero_copy_enabled" to false,
            "fq_codel_enabled" to false,
            "tcp_nodelay" to false,
            "udp_batch_io" to false,
        )
        Log.i(TAG, "adapter metadata for $tag level=${hints.level} intensity=${hints.intensity}")
        return extras
    }
}
