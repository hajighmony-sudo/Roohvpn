package com.roohvpn.aether

import com.roohvpn.ghost.global.GhostModManager

/**
 * پل یک‌خطی: extras اتر را از GHOST بساز و به کنترلر هسته بده.
 */
object AetherGhostBridge {

    fun buildAetherPlan(
        ghostExtras: Map<String, Any> = emptyMap(),
        base: AetherSmartPolicy.ProfileHints = AetherSmartPolicy.ProfileHints(),
    ): Map<String, Any> {
        val merged = ghostExtras.toMutableMap()
        if (GhostModManager.isEnabled()) {
            merged.putAll(
                mapOf(
                    "ghost_intensity" to GhostModManager.currentIntensity(),
                    "ghost_level" to GhostModManager.currentLevel(),
                ),
            )
            val cfg = GhostModManager.getConfig().manual
            merged["decoy_cdn_enabled"] = cfg.decoyCdnEnabled
            merged["hybrid_decoy"] = cfg.hybridDecoy
            merged["enable_fragmentation"] = cfg.fragmentation
        }
        val hints = AetherSmartPolicy.fromGhostExtras(merged, base)
        return AetherSmartPolicy.toEngineMap(hints) + mapOf(
            "aether_tunnel_pass_through" to true,
            "ghost_bound" to GhostModManager.isEnabled(),
        )
    }
}
