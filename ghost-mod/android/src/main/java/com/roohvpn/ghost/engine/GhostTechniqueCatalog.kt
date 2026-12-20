package com.roohvpn.ghost.engine

import com.roohvpn.ghost.GhostModConfig

/**
 * کاتالوگ تکنیک‌های اجرایی GHOST MOD v4.
 * هر تکنیک یک شناسه پایدار، سطح شدت پیشنهادی و وابستگی به هسته دارد.
 * سیاست (GhostModEngine) انتخاب می‌کند؛ لایه اجرا (Technique) hint/override تولید می‌کند.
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
        val cores: Set<String>, // empty = all supported
        val executable: Boolean,
        val descriptionFa: String,
    )

    val all: List<TechniqueMeta> = listOf(
        TechniqueMeta(TechniqueId.FRAGMENT_BASIC, "فرگمنت پایه", 10, setOf("xray", "sing-box", "aether"), true, "تکه‌تکه کردن ClientHello"),
        TechniqueMeta(TechniqueId.FRAGMENT_ADVANCED, "فرگمنت پیشرفته", 35, setOf("xray", "sing-box", "aether"), true, "چندشکاف + اندازه تصادفی + reassembly-aware"),
        TechniqueMeta(TechniqueId.DESYNC_FAKE, "دسینک / پکت جعلی", 45, setOf("xray", "sing-box"), true, "ارسال پکت جعلی قبل از ترافیک واقعی برای گیج کردن Active DPI"),
        TechniqueMeta(TechniqueId.UTLS_ROTATE, "چرخش uTLS", 20, setOf("xray", "sing-box", "aether"), true, "چرخش fingerprint کلاینت"),
        TechniqueMeta(TechniqueId.REALITY_HINT, "Reality / گواهی واقعی", 40, setOf("xray", "aether"), true, "استتار TLS به مقصد واقعی"),
        TechniqueMeta(TechniqueId.DECOY_CDN, "دکوی CDN", 30, setOf("xray", "sing-box", "aether"), true, "ظاهر ترافیک شبیه CDN معتبر"),
        TechniqueMeta(TechniqueId.IRANIAN_MORPH, "مورفینگ ایرانی", 50, setOf("xray", "sing-box", "aether"), true, "شبیه‌سازی الگوی اپ‌های داخلی (دیجی‌کالا، آپارات، روبیکا و…)"),
        TechniqueMeta(TechniqueId.HYBRID_DECOY, "دکوی ترکیبی", 55, setOf("xray", "sing-box", "aether"), true, "ترکیب CDN + مورفینگ ایرانی"),
        TechniqueMeta(TechniqueId.DUAL_PATH_RACE, "دو مسیر (گلوله+خمپاره)", 65, setOf("aether", "xray"), true, "مسیر مستقیم + مسیر پشتیبان موازی با racing"),
        TechniqueMeta(TechniqueId.LADDER_ADAPT, "نردبان تطبیقی", 0, emptySet(), true, "ارتقای خودکار سطح بر اساس فشار DPI"),
        TechniqueMeta(TechniqueId.PADDING_SHAPE, "نویز اندازه بسته", 40, setOf("xray", "sing-box"), true, "padding و شکل‌دهی آماری"),
        TechniqueMeta(TechniqueId.DOUBLE_HOP_HINT, "پرش دوگانه", 70, setOf("xray", "sing-box"), false, "hint زنجیره (نیاز به پشتیبانی هسته)"),
    )

    fun forIntensity(intensity: Int): List<TechniqueMeta> =
        all.filter { intensity >= it.minIntensity }

    fun forConfig(cfg: GhostModConfig): List<TechniqueId> {
        val m = cfg.manual
        val selected = mutableListOf<TechniqueId>()
        if (m.fragmentation) {
            selected += if (cfg.intensity >= 35) TechniqueId.FRAGMENT_ADVANCED else TechniqueId.FRAGMENT_BASIC
        }
        if (m.desynchronization || m.ttlFakePackets) selected += TechniqueId.DESYNC_FAKE
        if (m.utlsMimicry) selected += TechniqueId.UTLS_ROTATE
        if (m.reality) selected += TechniqueId.REALITY_HINT
        if (m.decoyCdnEnabled) selected += TechniqueId.DECOY_CDN
        if (m.iranianMorphing || m.iranianDecoyEnabled) selected += TechniqueId.IRANIAN_MORPH
        if (m.hybridDecoy) selected += TechniqueId.HYBRID_DECOY
        if (cfg.intensity >= 65) selected += TechniqueId.DUAL_PATH_RACE
        if (m.junkShape) selected += TechniqueId.PADDING_SHAPE
        if (m.doubleHop) selected += TechniqueId.DOUBLE_HOP_HINT
        selected += TechniqueId.LADDER_ADAPT
        return selected.distinct()
    }
}
