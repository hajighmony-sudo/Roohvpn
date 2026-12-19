package com.roohvpn.ghost.ui

/**
 * Catalog of launcher icons shown in:
 * Settings -> UI -> Icons
 */
object AppIconCatalog {

    data class AppIcon(
        val id: String,
        val fileName: String,
        val nameFa: String,
        val nameEn: String,
        val descriptionFa: String
    )

    val icons: List<AppIcon> = listOf(
        AppIcon("neon_iran", "icon_neon_iran.png", "سپر سه‌رنگ", "Neon Iran", "سپر نئون با رنگ‌های پرچم ایران و قفل"),
        AppIcon("rainbow_neon", "icon_rainbow_neon.png", "طیف نئون", "Rainbow Neon", "سپر و حلقه‌های نئون رنگین‌کمانی"),
        AppIcon("fluffy_orange", "icon_fluffy_orange.png", "مخملی نارنجی", "Fluffy Orange", "سپر و قفل پشمالو سفید-نارنجی"),
        AppIcon("ghost_blue", "icon_ghost_blue.png", "روح آبی", "Ghost Blue", "شبح آبی نئون روی سپر – مناسب GHOST MOD"),
        AppIcon("crimson_hood", "icon_crimson_hood.jpg", "سایه سرخ", "Crimson Hood", "چهره کلاه‌دار سرخ با چشم‌های درخشان")
    )

    fun findById(id: String): AppIcon? = icons.find { it.id == id }
    fun preferredForGhost(): AppIcon = icons.first { it.id == "ghost_blue" }
}
