package com.roohvpn.ghost.ui

import android.content.Context
import android.widget.Toast

/**
 * منطق بخش «آیکون‌ها» در تنظیمات › رابط کاربری.
 * UI (Compose/XML) باید لیست [AppIconCatalog.all] را نشان دهد و با کلیک [onIconSelected] را صدا بزند.
 */
object AppIconsSettingsSection {
    const val SECTION_ID = "ui_app_icons"
    const val TITLE_FA = "آیکون‌ها"
    const val TITLE_EN = "Icons"
    const val SUBTITLE_FA = "آیکون لانچر را انتخاب کنید"

    fun icons() = AppIconCatalog.all

    fun selectedId(context: Context): String = AppIconApplier.currentId(context)

    fun onIconSelected(context: Context, iconId: String) {
        val ok = AppIconApplier.apply(context, iconId)
        val name = AppIconCatalog.byId(iconId)?.titleFa ?: iconId
        val msg = if (ok) {
            "آیکون «$name» اعمال شد — ممکن است چند ثانیه طول بکشد"
        } else {
            "اعمال آیکون ناموفق بود"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    /** نام resource برای Glide/Coil/Compose painter — باید در res باشد. */
    fun previewResName(iconId: String): String =
        AppIconCatalog.byId(iconId)?.drawableResName ?: "ic_launcher"
}
