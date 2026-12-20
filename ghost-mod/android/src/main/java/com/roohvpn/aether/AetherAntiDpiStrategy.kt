package com.roohvpn.aether

/**
 * کاتالوگ ضد DPI اتر — شناسه سیاست (اجرا در هسته/GHOST).
 * روش ۱: ۱۱ حالت · روش ۲: چندمسیره گلوله/خمپاره.
 */
object AetherAntiDpiStrategy {

    enum class Mode(val id: Int, val titleFa: String, val generation: String) {
        // جدیدتر
        DECOY_DIAL(1, "Decoy Dial / مسیر نام ظاهری", "new"),
        REALITY(2, "Reality / گواهی واقعی", "new"),
        MASQUE_CAMO(3, "MASQUE استتار وب", "new"),
        UTLS_ROTATE(4, "چرخش uTLS", "new"),
        ADAPTIVE_LADDER(5, "نردبان تطبیقی", "new"),
        // کلاسیک‌تر
        FRAGMENT(6, "Fragmentation", "classic"),
        PADDING_SHAPE(7, "Padding / نویز شکل", "classic"),
        WS_GRPC_WRAP(8, "WebSocket / gRPC wrap", "classic"),
        MULTI_HOP(9, "Multi-hop", "classic"),
        DOMAIN_FRONT_STYLE(10, "Domain-front style", "classic"),
        // ترکیبی
        HYBRID_ALL(11, "ترکیبی همه لایه‌ها", "hybrid"),
    }

    /** استراتژی دوم: شلیک همزمان مسیر مستقیم + مسیر هوایی. */
    const val DUAL_PATH_BALLISTIC = "dual_path_ballistic"

    data class DualPathPlan(
        /** گلوله — مسیر مستقیم تعاملی */
        val bulletModes: List<Mode>,
        /** خمپاره — پیشران نسل جدید */
        val mortarBoostModes: List<Mode>,
        /** سر جنگی پس از عبور — ترکیب نو+کهنه */
        val warheadModes: List<Mode>,
        val raceBoth: Boolean = true,
    )

    fun dualPathDefault() = DualPathPlan(
        bulletModes = listOf(Mode.REALITY, Mode.MASQUE_CAMO, Mode.UTLS_ROTATE),
        mortarBoostModes = listOf(Mode.DECOY_DIAL, Mode.ADAPTIVE_LADDER),
        warheadModes = listOf(Mode.FRAGMENT, Mode.PADDING_SHAPE, Mode.REALITY, Mode.UTLS_ROTATE),
        raceBoth = true,
    )

    fun pickMode(dpiScore: Int, preferHybrid: Boolean): Mode = when {
        preferHybrid || dpiScore >= 75 -> Mode.HYBRID_ALL
        dpiScore >= 55 -> Mode.ADAPTIVE_LADDER
        dpiScore >= 40 -> Mode.MASQUE_CAMO
        dpiScore >= 25 -> Mode.REALITY
        else -> Mode.UTLS_ROTATE
    }
}
