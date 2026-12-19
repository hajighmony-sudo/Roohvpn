package com.roohvpn.ghost.core

import com.roohvpn.ghost.connect.GhostConnectInterceptor.ConnectionPlan

/**
 * Completes GHOST ↔ Aether wiring: fingerprints, MASQUE preference, Smart hints, underlay bias.
 * Does not claim packet-level morphing inside the Aether binary.
 */
object AetherGhostBridge {

    /** Fingerprints the Aether CLI actually understands. */
    val supportedFingerprints = setOf(
        "chrome", "chrome-120", "firefox", "semi-python", "go",
    )

    data class AetherGhostHints(
        val intensity: Int,
        val level: String,
        val tlsFingerprint: String?,
        val preferMasqueH2: Boolean,
        val preferUnderlayPsiphonOrTor: Boolean,
        val udpBatch: Boolean,
        val maxBacklogMs: Int,
        val zeroCopyLevel: String,
        val smartMeta: Map<String, Any>,
    )

    fun buildHints(plan: ConnectionPlan): AetherGhostHints {
        val extras = plan.engineExtras
        val rawFp = (extras["utls_fingerprint"] as? String)?.lowercase()?.trim().orEmpty()
        val fp = when {
            rawFp in supportedFingerprints -> rawFp
            rawFp.startsWith("chrome") -> "chrome"
            rawFp.startsWith("firefox") -> "firefox"
            plan.intensity >= 36 -> "chrome"
            else -> null
        }

        val preferH2 = plan.intensity >= 40 || extras["enable_fragmentation"] == true
        val preferUnderlay = plan.intensity >= 71 || plan.enableCovert

        val smartMeta = linkedMapOf<String, Any>(
            "ghost_active" to plan.ghostActive,
            "ghost_intensity" to plan.intensity,
            "ghost_level" to plan.level,
            "ghost_decoy" to plan.enableDecoy,
            "ghost_morph_pct" to plan.morphPercentage,
            "ghost_iranian_decoy" to (extras["iranian_decoy_enabled"] == true),
            "ghost_cdn_decoy" to (extras["decoy_cdn_enabled"] == true),
        )

        return AetherGhostHints(
            intensity = plan.intensity,
            level = plan.level,
            tlsFingerprint = fp,
            preferMasqueH2 = preferH2,
            preferUnderlayPsiphonOrTor = preferUnderlay,
            udpBatch = extras["udp_batch_io"] as? Boolean ?: (plan.intensity >= 36),
            maxBacklogMs = (extras["max_backlog_ms"] as? Number)?.toInt() ?: 50,
            zeroCopyLevel = (extras["zero_copy_level"] as? String) ?: "auto",
            smartMeta = smartMeta,
        )
    }

    /** Merge into Aether profile / CLI map before core start. */
    fun toProfileOverrides(hints: AetherGhostHints): Map<String, Any> {
        val m = linkedMapOf<String, Any>(
            "ghost_intensity" to hints.intensity,
            "ghost_level" to hints.level,
            "prefer_masque_http2" to hints.preferMasqueH2,
            "udp_batch" to hints.udpBatch,
            "max_backlog_ms" to hints.maxBacklogMs,
            "zero_copy_level" to hints.zeroCopyLevel,
        )
        hints.tlsFingerprint?.let { m["tls_fingerprint"] = it }
        if (hints.preferUnderlayPsiphonOrTor) {
            m["underlay_bias"] = "psiphon_or_tor"
        }
        m["smart_meta"] = hints.smartMeta
        return m
    }
}
