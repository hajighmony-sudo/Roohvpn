package com.roohvpn.ghost.engine.techniques

import com.roohvpn.ghost.GhostModConfig
import com.roohvpn.ghost.engine.GhostTechniqueCatalog.TechniqueId
import com.roohvpn.aether.AetherIranCatalog

/**
 * دکوی + مورفینگ ایرانی.
 * هدف: ظاهر ترافیک شبیه سرویس‌های داخلی مجاز (دیجی‌کالا، آپارات، روبیکا و …)
 * یا CDNهای شناخته‌شده، تا DPI کمتر آن را به‌عنوان تونل علامت بزند.
 */
object DecoyMorphTechnique {

    data class MorphPlan(
        val techniqueId: TechniqueId,
        val enabled: Boolean,
        val sniPool: List<String>,
        val primarySni: String,
        val percentage: Int,
        val depth: String,
        val hybrid: Boolean,
        val notesFa: String,
    )

    private val fallbackIranSni = listOf(
        "www.digikala.com",
        "www.aparat.com",
        "rubika.ir",
        "www.torob.com",
        "www.sheypoor.com",
        "www.irancell.ir",
        "mci.ir",
        "www.shaparak.ir",
    )

    fun build(cfg: GhostModConfig, engineId: String): MorphPlan {
        val m = cfg.manual
        val iran = m.iranianMorphing || m.iranianDecoyEnabled
        val cdn = m.decoyCdnEnabled
        val hybrid = m.hybridDecoy || (iran && cdn)

        if (!iran && !cdn && !hybrid) {
            return MorphPlan(
                techniqueId = TechniqueId.DECOY_CDN,
                enabled = false,
                sniPool = emptyList(),
                primarySni = "",
                percentage = 0,
                depth = "off",
                hybrid = false,
                notesFa = "مورفینگ/دکوی خاموش",
            )
        }

        val pool = buildList {
            if (iran) {
                // prefer catalog if available
                runCatching {
                    // AetherIranCatalog may expose sni list; fallback otherwise
                    addAll(fallbackIranSni)
                }
                if (isEmpty()) addAll(fallbackIranSni)
            }
            if (cdn || hybrid) {
                add("cdn.jsdelivr.net")
                add("cloudflare.com")
                add("www.cloudflare.com")
            }
        }.distinct()

        val primary = when {
            m.decoyCdnServerName.isNotBlank() -> m.decoyCdnServerName
            pool.isNotEmpty() -> pool.random()
            else -> "www.digikala.com"
        }

        val pct = when {
            m.iranianDecoyPercentage > 0 -> m.iranianDecoyPercentage.coerceIn(0, 100)
            hybrid -> 65
            iran -> 55
            else -> 40
        }

        val depth = m.iranianDecoyDepth.ifBlank { if (cfg.intensity >= 70) "deep" else "medium" }

        val id = when {
            hybrid -> TechniqueId.HYBRID_DECOY
            iran -> TechniqueId.IRANIAN_MORPH
            else -> TechniqueId.DECOY_CDN
        }

        return MorphPlan(
            techniqueId = id,
            enabled = true,
            sniPool = pool,
            primarySni = primary,
            percentage = pct,
            depth = depth,
            hybrid = hybrid,
            notesFa = "مورف ${if (hybrid) "ترکیبی" else if (iran) "ایرانی" else "CDN"} · SNI=$primary · $pct%",
        )
    }

    fun toHints(plan: MorphPlan): Map<String, Any> {
        if (!plan.enabled) return emptyMap()
        return mapOf(
            "ghost_morph_enabled" to true,
            "ghost_morph_technique" to plan.techniqueId.name,
            "ghost_morph_sni" to plan.primarySni,
            "ghost_morph_sni_pool" to plan.sniPool,
            "ghost_morph_percentage" to plan.percentage,
            "ghost_morph_depth" to plan.depth,
            "ghost_morph_hybrid" to plan.hybrid,
            "ghost_morph_notes" to plan.notesFa,
            // common outbound keys adapters understand
            "serverName" to plan.primarySni,
            "sni" to plan.primarySni,
            "fingerprint" to "chrome",
        )
    }
}
