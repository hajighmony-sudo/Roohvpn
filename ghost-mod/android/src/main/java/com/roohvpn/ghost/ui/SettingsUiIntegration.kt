package com.roohvpn.ghost.ui

import android.content.Context
import com.roohvpn.ghost.global.GhostModManager

/**
 * ردیف‌های تنظیمات برای همه تم‌ها.
 * DPI یاب = کاشی جدا با قابلیت ورود به صفحه [DpiYabSettingsScreen.ROUTE]
 */
object SettingsUiIntegration {

    data class Row(
        val id: String,
        val titleFa: String,
        val subtitleFa: String,
        val type: Type,
        /** اگر true با کلیک وارد صفحه جزئیات شو (نه فقط toggle). */
        val navigable: Boolean = false,
        val route: String? = null,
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
                subtitleFa = if (ghostOn) {
                    "روشن · شدت ${GhostModManager.currentIntensity()} · ضد DPI"
                } else {
                    "خاموش"
                },
                type = Type.GHOST_TOGGLE,
            ),
            Row(
                id = "ghost_open",
                titleFa = "تنظیمات GHOST",
                subtitleFa = "شدت · Decoy · صف · نردبان",
                type = Type.GHOST_OPEN,
                navigable = true,
                route = "settings/ghost",
            ),
            Row(
                id = DpiYabSettingsTile.ID,
                titleFa = DpiYabSettingsTile.TITLE_FA,
                subtitleFa = "ورود · اسکن شبکه و نشانه‌های DPI",
                type = Type.DPI_YAB,
                navigable = true,
                route = DpiYabSettingsScreen.ROUTE,
            ),
            Row(
                id = AppIconsSettingsSection.SECTION_ID,
                titleFa = AppIconsSettingsSection.TITLE_FA,
                subtitleFa = AppIconsSettingsSection.SUBTITLE_FA,
                type = Type.APP_ICONS,
                navigable = true,
                route = "settings/icons",
            ),
        )
    }

    fun onGhostToggle(context: Context, enabled: Boolean) {
        GhostModManager.setEnabled(context, enabled)
    }

    fun onDpiYabScan(context: Context, onReport: (com.roohvpn.ghost.dpi.DpiYabEngine.DpiYabReport) -> Unit) {
        // اسکن DPI یاب؛ پیشنهاد شدت فقط اگر کاربر بعداً ACTION_APPLY بزند یا apply=true
        GhostModManager.runDpiYab(context, applySuggestionToGhost = false, onDone = onReport)
    }

    fun onDpiYabApplySuggestion(context: Context, intensity: Int) {
        if (GhostModManager.isEnabled()) {
            GhostModManager.setIntensity(context, intensity)
        }
    }

    fun onIconClick(context: Context, iconId: String) {
        AppIconsSettingsSection.onIconSelected(context, iconId)
    }
}
