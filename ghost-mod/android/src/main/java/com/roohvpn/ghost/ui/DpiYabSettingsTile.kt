package com.roohvpn.ghost.ui

/**
 * کاشی تنظیمات «DPI یاب» — همه تم‌ها.
 * منطق کامل در [com.roohvpn.ghost.dpi.DpiYabEngine].
 */
object DpiYabSettingsTile {
    const val ID = "dpi_yab"
    const val TITLE_FA = "DPI یاب"
    const val TITLE_EN = "DPI Finder"
    const val SUBTITLE_FA = "تأخیر، IP، اپراتور، رادیو، نشانه‌های DPI"
    const val SUBTITLE_EN = "Latency, IP, carrier, radio, DPI signals"

    data class Spec(
        val id: String = ID,
        val titleFa: String = TITLE_FA,
        val titleEn: String = TITLE_EN,
        val subtitleFa: String = SUBTITLE_FA,
        val subtitleEn: String = SUBTITLE_EN,
        val enabled: Boolean = true,
        val comingSoon: Boolean = false,
    )

    val defaultSpec = Spec()
}
