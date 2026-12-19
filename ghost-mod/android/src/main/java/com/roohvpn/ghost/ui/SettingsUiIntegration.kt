package com.roohvpn.ghost.ui

import android.content.Context
import com.roohvpn.ghost.global.GhostModManager

/**
 * نقطه یکپارچه تنظیمات برای همه تم‌ها.
 * صفحه Settings اپ این ردیف‌ها را render کند.
 */
object SettingsUiIntegration {

    data class Row(
        val id: String,
        val titleFa: String,
        val subtitleFa: String,
        val type: Type,
    )

    enum class Type {
        GHOST_TOGGLE,
        GHOST_OPEN,
        DPI_YAB,
        APP_ICONS,
        ADVANCED,
    }

    fun rows(context: Context): List<Row> {
        GhostModManager.init(context)
        val ghostOn = GhostModManager.isEnabled()
        return listOf(
            Row(
                id = "ghost_toggle",
                titleFa = "GHOST MOD",
                subtitleFa = if (ghostOn) "روشن · شدت ${GhostModManager.currentIntensity()}" else "خاموش",
                type = Type.GHOST_TOGGLE,
            ),
            Row(
                id = "ghost_open",
                titleFa = "تنظیمات GHOST",
                subtitleFa = "دستی / خودکار · Decoy · صف · شدت",
                type = Type.GHOST_OPEN,
            ),
            Row(
                id = DpiYabSettingsTile.ID,
                titleFa = DpiYabSettingsTile.TITLE_FA,
                subtitleFa = DpiYabSettingsTile.SUBTITLE_FA,
                type = Type.DPI_YAB,
            ),
            Row(
                id = AppIconsSettingsSection.SECTION_ID,
                titleFa = AppIconsSettingsSection.TITLE_FA,
                subtitleFa = AppIconsSettingsSection.SUBTITLE_FA,
                type = Type.APP_ICONS,
            ),
        )
    }

    fun onGhostToggle(context: Context, enabled: Boolean) {
        GhostModManager.setEnabled(context, enabled)
    }

    fun onDpiYab(context: Context, onReport: (com.roohvpn.ghost.dpi.DpiYabEngine.DpiYabReport) -> Unit) {
        GhostModManager.runDpiYab(context, applySuggestionToGhost = true, onDone = onReport)
    }

    fun onIconClick(context: Context, iconId: String) {
        AppIconsSettingsSection.onIconSelected(context, iconId)
    }
}
