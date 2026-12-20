package com.roohvpn.ghost.ui

/**
 * کاشی تنظیمات «DPI یاب».
 * خروجی فعلی سنجه‌های کیفیت و دسترسی شبکه است؛ نه تشخیص قطعی DPI.
 */
object DpiYabSettingsTile {
    const val ID = "dpi_yab"
    const val TITLE_FA = "بررسی شبکه"
    const val TITLE_EN = "Network Diagnostics"
    const val SUBTITLE_FA = "DNS، زمان اتصال TCP، HTTPS و کیفیت شبکه"
    const val SUBTITLE_EN = "DNS, TCP connect time, HTTPS reachability and link quality"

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
