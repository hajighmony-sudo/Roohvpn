package com.roohvpn.ghost.ui

/** Settings -> UI -> Icons catalog */
object AppIconCatalog {
    data class AppIcon(
        val id: String,
        val fileName: String,
        val nameFa: String,
        val nameEn: String,
        val descriptionFa: String
    )

    val icons: List<AppIcon> = listOf(
        AppIcon("neon_iran", "icon_neon_iran.webp", "سپر سه‌رنگ", "Neon Iran", "سپر نئون با رنگ‌های پرچم ایران و قفل"),
        AppIcon("rainbow_neon", "icon_rainbow_neon.webp", "طیف نئون", "Rainbow Neon", "سپر و حلقه‌های نئون رنگین‌کمانی"),
        AppIcon("fluffy_orange", "icon_fluffy_orange.webp", "مخملی نارنجی", "Fluffy Orange", "سپر و قفل پشمالو سفید-نارنجی"),
        AppIcon("ghost_blue", "icon_ghost_blue.webp", "روح آبی", "Ghost Blue", "شبح آبی نئون روی سپر – مناسب GHOST MOD"),
        AppIcon("crimson_hood", "icon_crimson_hood.webp", "سایه سرخ", "Crimson Hood", "چهره کلاه‌دار سرخ با چشم‌های درخشان")
    )

    fun findById(id: String): AppIcon? = icons.find { it.id == id }
    fun preferredForGhost(): AppIcon = icons.first { it.id == "ghost_blue" }
}
