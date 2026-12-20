package com.roohvpn.ghost.engine

import com.roohvpn.ghost.GhostModConfig

/**
 * Capability inventory for GHOST MOD.
 *
 * executable=true means a real per-core configuration adapter exists. It does
 * not mean every profile/core combination supports the feature: callers must
 * still check the generated profile and GhostCoreAdapterCatalog report.
 */
object GhostTechniqueCatalog {

    enum class TechniqueId {
        FRAGMENT_BASIC,
        FRAGMENT_ADVANCED,
        DESYNC_FAKE,
        UTLS_ROTATE,
        REALITY_HINT,
        DECOY_CDN,
        IRANIAN_MORPH,
        HYBRID_DECOY,
        DUAL_PATH_RACE,
        LADDER_ADAPT,
        PADDING_SHAPE,
        DOUBLE_HOP_HINT,
    }

    data class TechniqueMeta(
        val id: TechniqueId,
        val titleFa: String,
        val minIntensity: Int,
        val cores: Set<String>,
        val executable: Boolean,
        val descriptionFa: String,
    )

    val all: List<TechniqueMeta> = listOf(
        TechniqueMeta(
            TechniqueId.FRAGMENT_BASIC, "Fragment پایه", 0,
            setOf("xray", "sing-box", "aether"), true,
            "فقط در مسیرهای TLS سازگار؛ Aether فقط MASQUE/H2 و sing-box فقط outboundهای پشتیبانی‌شده.",
        ),
        TechniqueMeta(
            TechniqueId.FRAGMENT_ADVANCED, "Fragment پیشرفته", 35,
            setOf("xray", "sing-box", "aether"), false,
            "چندشکاف و split پیشرفته در آداپتورهای فعلی به‌صورت عمومی پیاده‌سازی نشده است.",
        ),
        TechniqueMeta(
            TechniqueId.DESYNC_FAKE, "Desync / Fake Packet", 45,
            emptySet(), false,
            "در مسیر اجرایی فعلی Fake Packet، TTL یا دست‌کاری sequence/checksum وجود ندارد.",
        ),
        TechniqueMeta(
            TechniqueId.UTLS_ROTATE, "uTLS fingerprint", 20,
            setOf("xray", "sing-box", "aether"), true,
            "فقط fingerprintهای مجاز و outboundهای سازگار؛ Aether به presetهای CLI محدود است.",
        ),
        TechniqueMeta(
            TechniqueId.REALITY_HINT, "Reality profile", 40,
            setOf("xray"), false,
            "Reality بخشی از پروفایل واردشده است و GHOST آن را به‌صورت عمومی تحمیل یا بازنویسی نمی‌کند.",
        ),
        TechniqueMeta(
            TechniqueId.DECOY_CDN, "CDN Decoy", 30,
            emptySet(), false,
            "ساخت ترافیک Decoy یا CDN جعلی در آداپتورهای فعلی پیاده‌سازی نشده است.",
        ),
        TechniqueMeta(
            TechniqueId.IRANIAN_MORPH, "Iranian Morph", 50,
            emptySet(), false,
            "شبیه‌سازی ترافیک برنامه‌ها یا مورفینگ بسته در موتورهای فعلی پیاده‌سازی نشده است.",
        ),
        TechniqueMeta(
            TechniqueId.HYBRID_DECOY, "Hybrid Decoy", 55,
            emptySet(), false,
            "ترکیب چند روش Decoy فعلاً policy/UI است و مسیر اجرایی واقعی ندارد.",
        ),
        TechniqueMeta(
            TechniqueId.DUAL_PATH_RACE, "Dual Path Race", 65,
            emptySet(), false,
            "اتصال موازی دو تونل و انتخاب برنده در مسیر داده پیاده‌سازی نشده است.",
        ),
        TechniqueMeta(
            TechniqueId.LADDER_ADAPT, "Adaptive Ladder", 0,
            emptySet(), false,
            "نردبان فعلی وضعیت/سیاست است؛ تشخیص معتبر DPI و تغییر خودکار مسیر بر اساس آن فعال نیست.",
        ),
        TechniqueMeta(
            TechniqueId.PADDING_SHAPE, "Packet Padding / Shape", 40,
            emptySet(), false,
            "Padding و traffic shaping عمومی در آداپتورهای فعلی وجود ندارد.",
        ),
        TechniqueMeta(
            TechniqueId.DOUBLE_HOP_HINT, "Double Hop", 70,
            emptySet(), false,
            "پرش دوگانه فقط وقتی پروفایل/هسته واقعاً زنجیره را پشتیبانی کند؛ GHOST عمومی آن را فعال نمی‌کند.",
        ),
    )

    /** Only features with a real adapter are returned as actionable capabilities. */
    fun forIntensity(intensity: Int): List<TechniqueMeta> =
        all.filter { it.executable && intensity >= it.minIntensity }

    /** Returns only explicitly configured, currently adapter-backed feature requests. */
    fun forConfig(cfg: GhostModConfig): List<TechniqueId> {
        if (!cfg.enabled) return emptyList()
        val manual = cfg.manual
        return buildList {
            if (manual.fragmentation) add(TechniqueId.FRAGMENT_BASIC)
            if (manual.utlsMimicry) add(TechniqueId.UTLS_ROTATE)
        }
    }

    fun unsupportedForConfig(cfg: GhostModConfig): List<TechniqueId> {
        if (!cfg.enabled) return emptyList()
        val manual = cfg.manual
        return buildList {
            if (manual.desynchronization || manual.ttlFakePackets) add(TechniqueId.DESYNC_FAKE)
            if (manual.reality) add(TechniqueId.REALITY_HINT)
            if (manual.decoyCdnEnabled) add(TechniqueId.DECOY_CDN)
            if (manual.iranianMorphing || manual.iranianDecoyEnabled) add(TechniqueId.IRANIAN_MORPH)
            if (manual.hybridDecoy) add(TechniqueId.HYBRID_DECOY)
            if (cfg.intensity >= 65) add(TechniqueId.DUAL_PATH_RACE)
            if (manual.junkShape) add(TechniqueId.PADDING_SHAPE)
            if (manual.doubleHop) add(TechniqueId.DOUBLE_HOP_HINT)
        }.distinct()
    }
}
