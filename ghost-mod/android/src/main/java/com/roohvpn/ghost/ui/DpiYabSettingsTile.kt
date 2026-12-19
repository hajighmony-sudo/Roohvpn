package com.roohvpn.ghost.ui

/**
 * Settings tile: «DPI یاب» — visible in ALL themes.
 * Behavior phase-1: placeholder only; logic comes later per product owner.
 */
object DpiYabSettingsTile {
    const val ID = "dpi_yab"
    const val TITLE_FA = "DPI یاب"
    const val TITLE_EN = "DPI Finder"
    const val SUBTITLE_FA = "به‌زودی — تشخیص و تحلیل DPI"
    const val SUBTITLE_EN = "Coming soon — DPI detection"

    /** Place this id in every settings list / bento grid (Classic, Bento, Glass, Noir, …). */
    data class Spec(
        val id: String = ID,
        val titleFa: String = TITLE_FA,
        val titleEn: String = TITLE_EN,
        val subtitleFa: String = SUBTITLE_FA,
        val subtitleEn: String = SUBTITLE_EN,
        val enabled: Boolean = true,
        val comingSoon: Boolean = true,
    )

    val defaultSpec = Spec()

    /** Call when user taps the tile — phase 1 shows placeholder only. */
    fun onTap(openPlaceholder: () -> Unit) {
        openPlaceholder()
    }
}
