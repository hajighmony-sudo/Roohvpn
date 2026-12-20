package com.roohvpn.ghost.dpi

import android.content.Context
import com.roohvpn.ghost.global.GhostModManager
import com.roohvpn.ghost.ui.DpiYabSettingsTile

/**
 * صفحه مستقل «DPI یاب» داخل تنظیمات (نه داخل GHOST).
 * UI اپ: با ورود از کاشی SettingsUiIntegration.DPI_YAB_SECTION این مدل را bind کند.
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
        Action("scan", "شروع اسکن کامل"),
        Action("scan_latency", "فقط تأخیر و کیفیت"),
        Action("scan_radio", "فقط رادیو و اپراتور"),
        Action("toggle_apply_ghost", "اعمال پیشنهاد شدت به GHOST (اختیاری)"),
    )

    fun sectionsAfterReport(r: DpiYabEngine.DpiYabReport): List<Pair<String, String>> = listOf(
        "امتیاز DPI" to "${r.dpiScore} · سطح ${r.dpiLevel}",
        "شدت پیشنهادی GHOST" to "${r.suggestedGhostIntensity} (فقط اگر کاربر تأیید کند)",
        "تأخیر" to "min=${r.latency.minMs} avg=${r.latency.avgMs} max=${r.latency.maxMs} jitter=${r.latency.jitterMs.toInt()}",
        "Timeout" to "${(r.latency.timeoutRate * 100).toInt()}%",
        "شبکه" to "${r.ipOperator.networkType} · ${r.ipOperator.operatorName ?: "—"} · MCC/MNC ${r.ipOperator.mcc}/${r.ipOperator.mnc}",
        "پهنای باند گزارش‌شده" to "↓${r.ipOperator.linkDownstreamKbps} ↑${r.ipOperator.linkUpstreamKbps} kbps",
        "رادیو" to if (r.radio.available) r.radio.metrics.entries.joinToString { "${it.key}=${it.value}" } else r.radio.notes,
        "ناهنجاری‌ها" to if (r.anomalies.isEmpty()) "—" else r.anomalies.joinToString(),
    )

    fun runScan(context: Context, applyToGhost: Boolean, onDone: (DpiYabEngine.DpiYabReport) -> Unit) {
        GhostModManager.runDpiYab(context, applySuggestionToGhost = applyToGhost, onDone = onDone)
    }
}
