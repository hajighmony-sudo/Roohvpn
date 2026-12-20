package com.roohvpn.ghost.engine.techniques

import com.roohvpn.ghost.GhostModConfig
import com.roohvpn.ghost.engine.GhostTechniqueCatalog.TechniqueId

/**
 * Dual-Path (گلوله + خمپاره) — استراتژی چندمسیره از اتر هوشمند Ultra.
 * مسیر A (گلوله): مستقیم، سریع، Reality/MASQUE + fingerprint.
 * مسیر B (خمپاره): پشتیبان با Decoy + ladder قوی‌تر.
 * racing: هر کدام زودتر handshake موفق داد، ترافیک واقعی روی آن می‌ماند.
 */
object DualPathTechnique {

    data class PathSpec(
        val name: String,
        val role: String, // "bullet" | "mortar"
        val antiDpiMode: Int,
        val preferProtocol: String,
        val morph: Boolean,
        val desync: Boolean,
        val fragmentLevel: String,
    )

    data class DualPlan(
        val techniqueId: TechniqueId = TechniqueId.DUAL_PATH_RACE,
        val enabled: Boolean,
        val primary: PathSpec,
        val secondary: PathSpec,
        val raceTimeoutMs: Int,
        val notesFa: String,
    )

    fun build(cfg: GhostModConfig, engineId: String): DualPlan {
        val want = cfg.intensity >= 65 || cfg.manual.hybridDecoy || cfg.manual.doubleHop
        if (!want) {
            return DualPlan(
                enabled = false,
                primary = PathSpec("off", "bullet", 0, "auto", false, false, "off"),
                secondary = PathSpec("off", "mortar", 0, "auto", false, false, "off"),
                raceTimeoutMs = 0,
                notesFa = "Dual-Path خاموش (شدت < 65)",
            )
        }

        val bullet = PathSpec(
            name = "bullet",
            role = "bullet",
            antiDpiMode = if (cfg.intensity >= 80) 11 else 5,
            preferProtocol = if (engineId.contains("aether", true)) "masque" else "reality",
            morph = false,
            desync = cfg.intensity >= 70,
            fragmentLevel = if (cfg.intensity >= 50) "medium" else "light",
        )

        val mortar = PathSpec(
            name = "mortar",
            role = "mortar",
            antiDpiMode = 11,
            preferProtocol = if (engineId.contains("aether", true)) "gool" else "xhttp",
            morph = true,
            desync = true,
            fragmentLevel = "strong",
        )

        return DualPlan(
            enabled = true,
            primary = bullet,
            secondary = mortar,
            raceTimeoutMs = 3500,
            notesFa = "گلوله=${bullet.preferProtocol} · خمپاره=${mortar.preferProtocol} · race ${3500}ms",
        )
    }

    fun toHints(plan: DualPlan): Map<String, Any> {
        if (!plan.enabled) return emptyMap()
        return mapOf(
            "ghost_dual_path" to true,
            "ghost_dual_primary" to mapOf(
                "role" to plan.primary.role,
                "anti_dpi_mode" to plan.primary.antiDpiMode,
                "protocol" to plan.primary.preferProtocol,
                "morph" to plan.primary.morph,
                "desync" to plan.primary.desync,
                "fragment" to plan.primary.fragmentLevel,
            ),
            "ghost_dual_secondary" to mapOf(
                "role" to plan.secondary.role,
                "anti_dpi_mode" to plan.secondary.antiDpiMode,
                "protocol" to plan.secondary.preferProtocol,
                "morph" to plan.secondary.morph,
                "desync" to plan.secondary.desync,
                "fragment" to plan.secondary.fragmentLevel,
            ),
            "ghost_dual_race_ms" to plan.raceTimeoutMs,
            "ghost_dual_notes" to plan.notesFa,
            "aether_anti_dpi_mode" to plan.primary.antiDpiMode,
            "aether_dual_path_ballistic" to true,
        )
    }
}
