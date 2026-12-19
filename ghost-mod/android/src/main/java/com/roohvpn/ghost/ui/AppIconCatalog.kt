package com.roohvpn.ghost.ui

/**
 * کاتالوگ آیکون‌های لانچر برای بخش تنظیمات › رابط کاربری › آیکون‌ها.
 * drawableResName باید با PNG/WebP داخل res/mipmap یا drawable یکی باشد.
 */
object AppIconCatalog {

    data class AppIcon(
        val id: String,
        val titleFa: String,
        val titleEn: String,
        val drawableResName: String,
        val activityAlias: String,
        val descriptionFa: String = "",
    )

    val all: List<AppIcon> = listOf(
        AppIcon(
            id = "fluffy_orange",
            titleFa = "مخملی نارنجی",
            titleEn = "Fluffy Orange",
            drawableResName = "ic_launcher_fluffy_orange",
            activityAlias = "com.roohvpn.launcher.IconFluffyOrange",
            descriptionFa = "سپر پشمالو سفید و نارنجی",
        ),
        AppIcon(
            id = "neon_blue",
            titleFa = "نئون آبی",
            titleEn = "Neon Blue",
            drawableResName = "ic_launcher_neon_blue",
            activityAlias = "com.roohvpn.launcher.IconNeonBlue",
            descriptionFa = "سپر و قفل نئون آبی",
        ),
        AppIcon(
            id = "tricolor_iran",
            titleFa = "سپر سه‌رنگ",
            titleEn = "Tricolor Iran",
            drawableResName = "ic_launcher_tricolor",
            activityAlias = "com.roohvpn.launcher.IconTricolor",
            descriptionFa = "نئون سبز سفید قرمز",
        ),
        AppIcon(
            id = "amber_badge",
            titleFa = "نشان کهربایی",
            titleEn = "Amber Badge",
            drawableResName = "ic_launcher_amber_badge",
            activityAlias = "com.roohvpn.launcher.IconAmberBadge",
            descriptionFa = "ROOH با نشان VPN نارنجی",
        ),
        AppIcon(
            id = "ghost_blue",
            titleFa = "روح آبی",
            titleEn = "Ghost Blue",
            drawableResName = "ic_launcher_ghost_blue",
            activityAlias = "com.roohvpn.launcher.IconGhostBlue",
            descriptionFa = "شبح آبی و نوشته Rooh",
        ),
        AppIcon(
            id = "crimson_shadow",
            titleFa = "سایه سرخ",
            titleEn = "Crimson Shadow",
            drawableResName = "ic_launcher_crimson_shadow",
            activityAlias = "com.roohvpn.launcher.IconCrimsonShadow",
            descriptionFa = "هودی قرمز با چشمان درخشان",
        ),
        AppIcon(
            id = "rainbow_neon",
            titleFa = "طیف نئون",
            titleEn = "Rainbow Neon",
            drawableResName = "ic_launcher_rainbow_neon",
            activityAlias = "com.roohvpn.launcher.IconRainbowNeon",
            descriptionFa = "سپر رنگین‌کمان نئون",
        ),
        AppIcon(
            id = "crimson_gold",
            titleFa = "شبح سرخ‌طلایی",
            titleEn = "Crimson Gold",
            drawableResName = "ic_launcher_crimson_gold",
            activityAlias = "com.roohvpn.launcher.IconCrimsonGold",
            descriptionFa = "هودی سرخ با قفل طلایی",
        ),
    )

    fun byId(id: String): AppIcon? = all.find { it.id == id }

    const val PREF_KEY = "settings_ui_app_icon_id"
    const val DEFAULT_ID = "tricolor_iran"
}
