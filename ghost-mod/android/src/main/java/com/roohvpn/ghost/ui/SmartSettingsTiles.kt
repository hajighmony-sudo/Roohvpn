package com.roohvpn.ghost.ui

import com.roohvpn.flasher.FlasherSmartTile

/**
 * فهرست کاشی‌های بنتو تنظیمات هوشمند.
 */
object SmartSettingsTiles {

    data class Tile(
        val id: String,
        val titleFa: String,
        val subtitleFa: String,
        val route: String?,
        val toggleable: Boolean = false,
    )

    fun all(): List<Tile> = listOf(
        Tile(
            id = "ghost_mod",
            titleFa = "GHOST MOD",
            subtitleFa = "ضد DPI · استتار · شدت",
            route = "smart_settings/ghost",
            toggleable = true,
        ),
        Tile(
            id = FlasherSmartTile.ID,
            titleFa = FlasherSmartTile.TITLE_FA,
            subtitleFa = FlasherSmartTile.SUBTITLE_FA,
            route = FlasherSmartTile.ROUTE,
            toggleable = true,
        ),
    )
}
