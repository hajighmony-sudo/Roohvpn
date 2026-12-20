package com.roohvpn.ghost.engine.techniques

import com.roohvpn.ghost.GhostModConfig
import com.roohvpn.ghost.engine.GhostTechniqueCatalog.TechniqueId

/**
 * دسینک / Fake Packet — تکنیک اجرایی برای Active DPI.
 * خروجی: map از hintهایی که آداپتور هسته (Xray/sing-box) می‌تواند به outbound اعمال کند.
 * اجرای واقعی در سطح packet روی Android بدون root محدود است؛ این لایه policy + config injection است.
 */
object DesyncTechnique {

    data class DesyncPlan(
        val techniqueId: TechniqueId = TechniqueId.DESYNC_FAKE,
        val enabled: Boolean,
        val mode: String,           // "ttl_low" | "bad_checksum" | "split_syn" | "fake_before_ch"
        val fakeCount: Int,
        val ttl: Int,
        val intensityBoost: Int,
        val notesFa: String,
    )

    fun build(cfg: GhostModConfig, engineId: String): DesyncPlan {
        val m = cfg.manual
        val want = m.desynchronization || m.ttlFakePackets || cfg.intensity >= 45
        if (!want) {
            return DesyncPlan(enabled = false, mode = "off", fakeCount = 0, ttl = 64, intensityBoost = 0, notesFa = "غیرفعال")
        }

        val mode = when {
            cfg.intensity >= 80 -> "fake_before_ch"
            m.ttlFakePackets && cfg.intensity >= 60 -> "ttl_low"
            cfg.intensity >= 50 -> "split_syn"
            else -> "ttl_low"
        }

        val fakeCount = when (cfg.intensity) {
            in 0..49 -> 1
            in 50..74 -> 2
            else -> 3
        }

        val ttl = when (mode) {
            "ttl_low" -> 3
            else -> 64
        }

        return DesyncPlan(
            enabled = true,
            mode = mode,
            fakeCount = fakeCount,
            ttl = ttl,
            intensityBoost = 15,
            notesFa = "دسینک $mode برای $engineId — شدت ${cfg.intensity}",
        )
    }

    /** تبدیل به map قابل تزریق در buildPlan / adapter */
    fun toHints(plan: DesyncPlan): Map<String, Any> {
        if (!plan.enabled) return emptyMap()
        return mapOf(
            "ghost_desync_enabled" to true,
            "ghost_desync_mode" to plan.mode,
            "ghost_desync_fake_count" to plan.fakeCount,
            "ghost_desync_ttl" to plan.ttl,
            "ghost_desync_notes" to plan.notesFa,
            // Xray-style fragment + desync hints (adapters interpret)
            "fragment" to mapOf(
                "packets" to listOf("tlshello"),
                "length" to "100-200",
                "interval" to "10-20",
            ),
            "desync_hint" to plan.mode,
        )
    }
}
