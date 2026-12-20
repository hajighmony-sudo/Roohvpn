package com.roohvpn.ghost.ui

import android.content.Context
import com.roohvpn.ghost.global.GhostModManager

/**
 * ردیف‌های تنظیمات برای همه تم‌ها.
 * DPI یاب = بخش جدا با قابلیت ورود به صفحه خودش (نه زیرمجموعه GHOST).
 */
object SettingsUiIntegration {

    data class Row(
        val id: String,
        val titleFa: String,
        val subtitleFa: String,
        val type: Type,
        /** اگر true با ضربه وارد صفحه جزئیات می‌شود */
        val navigable: Boolean = true,
    )

    enum class Type {
        GHOST_TOGGLE,
        GHOST_OPEN,
        DPI_YAB_SECTION,
        APP_ICONS,
        AETHER_SMART,
        ADVANCED,
    }

    fun rows(context: Context): List<Row> {
        GhostModManager.init(context)
        val ghostOn = GhostModManager.isEnabled()
        return listOf(
            Row(
                id = "ghost_toggle",
                titleFa = "GHOST MOD",
                subtitleFa = if (ghostOn) {
                    "روشن · شدت ${GhostModManager.currentIntensity()} · ${GhostModManager.currentLevel()}"
                } else {
                    "خاموش — ضد DPI و استتار تونل"
                },
                type = Type.GHOST_TOGGLE,
                navigable = false,
            ),
            Row(
                id = "ghost_open",
                titleFa = "تنظیمات GHOST",
                subtitleFa = "نردبان ZX · Decoy · صف · شدت · همه هسته‌ها",
                type = Type.GHOST_OPEN,
                navigable = true,
            ),
            Row(
                id = "dpi_yab_section",
                titleFa = "DPI یاب",
                subtitleFa = "تحلیل شبکه، تأخیر، اپراتور، رادیو — جدا از GHOST",
                type = Type.DPI_YAB_SECTION,
                navigable = true,
            ),
            Row(
                id = "aether_smart",
                titleFa = "اتر هوشمند",
                subtitleFa = "masque / gool / dialMode / SNI / اسکن",
                type = Type.AETHER_SMART,
                navigable = true,
            ),
            Row(
                id = AppIconsSettingsSection.SECTION_ID,
                titleFa = AppIconsSettingsSection.TITLE_FA,
                subtitleFa = AppIconsSettingsSection.SUBTITLE_FA,
                type = Type.APP_ICONS,
                navigable = true,
            ),
        )
    }

    fun onGhostToggle(context: Context, enabled: Boolean) {
        GhostModManager.setEnabled(context, enabled)
    }
}
