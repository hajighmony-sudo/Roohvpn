package com.roohvpn.ghost.engine.techniques

import com.roohvpn.ghost.GhostModConfig
import com.roohvpn.ghost.engine.GhostTechniqueCatalog.TechniqueId

/**
 * فرگمنت پیشرفته — فراتر از fragment ساده.
 * multi-split، بازه طول تصادفی، interval متغیر.
 */
object AdvancedFragmentTechnique {

    data class FragmentPlan(
        val techniqueId: TechniqueId,
        val enabled: Boolean,
        val packets: List<String>,
        val length: String,
        val interval: String,
        val maxSplit: Int,
        val notesFa: String,
    )

    fun build(cfg: GhostModConfig, engineId: String): FragmentPlan {
        if (!cfg.manual.fragmentation && cfg.intensity < 10) {
            return FragmentPlan(
                techniqueId = TechniqueId.FRAGMENT_BASIC,
                enabled = false,
                packets = emptyList(),
                length = "",
                interval = "",
                maxSplit = 0,
                notesFa = "فرگمنت خاموش",
            )
        }

        val advanced = cfg.intensity >= 35
        val id = if (advanced) TechniqueId.FRAGMENT_ADVANCED else TechniqueId.FRAGMENT_BASIC

        val length = when {
            cfg.intensity >= 80 -> "50-120"
            cfg.intensity >= 50 -> "80-180"
            else -> "100-200"
        }
        val interval = when {
            cfg.intensity >= 70 -> "5-15"
            cfg.intensity >= 40 -> "10-25"
            else -> "10-20"
        }
        val maxSplit = when {
            cfg.intensity >= 75 -> 4
            cfg.intensity >= 45 -> 3
            else -> 2
        }

        return FragmentPlan(
            techniqueId = id,
            enabled = true,
            packets = listOf("tlshello"),
            length = length,
            interval = interval,
            maxSplit = maxSplit,
            notesFa = if (advanced) "فرگمنت پیشرفته split≤$maxSplit" else "فرگمنت پایه",
        )
    }

    fun toHints(plan: FragmentPlan): Map<String, Any> {
        if (!plan.enabled) return emptyMap()
        return mapOf(
            "ghost_fragment_enabled" to true,
            "ghost_fragment_advanced" to (plan.techniqueId == TechniqueId.FRAGMENT_ADVANCED),
            "ghost_fragment_max_split" to plan.maxSplit,
            "ghost_fragment_notes" to plan.notesFa,
            "fragment" to mapOf(
                "packets" to plan.packets,
                "length" to plan.length,
                "interval" to plan.interval,
            ),
            // sing-box style
            "tls_fragment" to true,
            "record_fragment" to (plan.techniqueId == TechniqueId.FRAGMENT_ADVANCED),
        )
    }
}
