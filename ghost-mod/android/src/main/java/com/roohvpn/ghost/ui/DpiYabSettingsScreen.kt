package com.roohvpn.ghost.ui

/**
 * صفحه مستقل «DPI یاب» داخل تنظیمات (نه زیرمجموعه GHOST).
 *
 * جریان UI:
 *   تنظیمات → کاشی «DPI یاب» → این صفحه
 *   - دکمه «شروع اسکن»
 *   - نمایش latency / IP / radio / anomalies / score
 *   - دکمه اختیاری «اعمال شدت پیشنهادی روی GHOST»
 *
 * منطق اسکن: [com.roohvpn.ghost.dpi.DpiYabEngine]
 * ورود از تنظیمات: [DpiYabSettingsTile] + [SettingsUiIntegration]
 */
object DpiYabSettingsScreen {
    const val ROUTE = "settings/dpi_yab"
    const val TITLE_FA = "DPI یاب"
    const val TITLE_EN = "DPI Finder"

    const val ACTION_SCAN = "scan"
    const val ACTION_APPLY_TO_GHOST = "apply_to_ghost"
    const val ACTION_BACK = "back"

    /** زیر‌متن‌های UI */
    object Copy {
        const val introFa =
            "DPI یاب کیفیت شبکه، تأخیر، اپراتور و نشانه‌های فیلترینگ را می‌سنجد. این بخش جدا از GHOST MOD است."
        const val scanFa = "شروع اسکن"
        const val applyFa = "اعمال شدت پیشنهادی روی GHOST"
        const val noteFa = "اعمال روی GHOST فقط وقتی GHOST روشن باشد اثر دارد."
    }
}
