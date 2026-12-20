package com.roohvpn.ghost.dpi

import android.content.Context
import com.roohvpn.ghost.global.GhostModManager
import com.roohvpn.ghost.ui.DpiYabSettingsTile

/**
 * صفحهٔ مستقل ارزیابی کیفیت شبکه.
 * نتایج این صفحه تشخیص قطعی DPI یا پیشنهاد خودکار شدت GHOST نیستند.
 */
object DpiYabSettingsScreen {

    const val ROUTE = "settings/dpi_yab"
    const val TITLE_FA = DpiYabSettingsTile.TITLE_FA

    data class UiState(
        val scanning: Boolean = false,
        val lastReport: DpiYabEngine.DpiYabReport? = null,
        val applySuggestionToGhost: Boolean = false,
        val error: String? = null,
    )

    data class Action(
        val id: String,
        val titleFa: String,
    )

    val actions = listOf(
        Action("scan", "بررسی کیفیت شبکه"),
        Action("scan_latency", "فقط DNS و زمان اتصال"),
    )

    fun sectionsAfterReport(r: DpiYabEngine.DpiYabReport): List<Pair<String, String>> = listOf(
        "امتیاز ناهنجاری شبکه" to "${r.networkAnomalyScore}/100 · ${r.networkCondition}",
        "وضعیت DPI" to "نامشخص؛ این آزمون برای تشخیص نوع یا شدت DPI کافی نیست.",
        "پیشنهاد شدت GHOST" to "ارائه نمی‌شود؛ شدت را کاربر تعیین می‌کند.",
        "زمان اتصال TCP" to "min=${r.latency.minMs} avg=${r.latency.avgMs} max=${r.latency.maxMs} ms",
        "پراکندگی زمان اتصال مقصدها" to "${r.latency.latencyDispersionMs.toInt()} ms · این مقدار jitter بسته نیست.",
        "نرخ شکست پروب‌ها" to "${(r.latency.failedProbeRate * 100).toInt()}٪",
        "شبکه" to "${r.network.networkType} · اینترنت تأییدشده: ${if (r.network.validated) "بله" else "خیر"}",
        "پهنای‌باند گزارش‌شده" to "↓${r.network.linkDownstreamKbps} ↑${r.network.linkUpstreamKbps} kbps",
        "IP و MTU" to "IPv4: ${if (r.network.hasIpv4) "بله" else "خیر"} · IPv6: ${if (r.network.hasIpv6) "بله" else "خیر"} · MTU: ${r.network.interfaceMtu ?: "نامشخص"}",
        "ناهنجاری‌های شبکه" to if (r.anomalies.isEmpty()) "موردی ثبت نشد" else r.anomalies.joinToString(),
        "توضیح" to r.interpretationFa,
        "مصرف داده" to "شمارندهٔ کلی دستگاه است و مصرف اختصاصی VPN یا Aether نیست.",
    )

    fun runScan(
        context: Context,
        onDone: (DpiYabEngine.DpiYabReport) -> Unit,
    ) {
        // Network diagnostics do not produce a DPI-derived intensity recommendation.
        GhostModManager.runDpiYab(context, applySuggestionToGhost = false, onDone = onDone)
    }

    /** Compatibility overload; the legacy toggle is intentionally ignored. */
    @Deprecated("Network diagnostics do not produce a DPI-derived GHOST suggestion.")
    fun runScan(
        context: Context,
        @Suppress("UNUSED_PARAMETER") applyToGhost: Boolean,
        onDone: (DpiYabEngine.DpiYabReport) -> Unit,
    ) = runScan(context, onDone)
}
