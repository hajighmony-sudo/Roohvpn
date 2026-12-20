package com.roohvpn.flasher

import android.content.Context

/**
 * کاشی «فلاشر» در صفحه تنظیمات هوشمند (Bento).
 * فقط بخش فلاشر — بر اساس FlasherController / ZX VPN.
 */
object FlasherSmartTile {
    const val ID = "flasher"
    const val TITLE_FA = "فلاشر"
    const val TITLE_EN = "Flasher"
    const val SUBTITLE_FA = "چراغ‌قوه برای اتصال و قطع VPN"
    const val SUBTITLE_EN = "Torch signals for VPN connect / disconnect"
    const val ROUTE = "smart_settings/flasher"

    data class UiState(
        val enabled: Boolean,
        val connectFirstOnMs: Int,
        val connectSecondOnMs: Int,
        val disconnectBlinkCount: Int,
        val disconnectIntervalMs: Int,
    )

    fun loadState(context: Context): UiState {
        val c = FlasherPrefs(context).load()
        return UiState(
            enabled = c.enabled,
            connectFirstOnMs = c.connectFirstOnMs,
            connectSecondOnMs = c.connectSecondOnMs,
            disconnectBlinkCount = c.disconnectBlinkCount,
            disconnectIntervalMs = c.disconnectIntervalMs,
        )
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        val prefs = FlasherPrefs(context)
        prefs.save(prefs.load().copy(enabled = enabled))
    }

    fun save(
        context: Context,
        enabled: Boolean,
        connectFirstOnMs: Int,
        connectSecondOnMs: Int,
        disconnectBlinkCount: Int,
        disconnectIntervalMs: Int,
    ) {
        FlasherPrefs(context).save(
            FlasherConfig(
                enabled = enabled,
                connectFirstOnMs = connectFirstOnMs,
                connectSecondOnMs = connectSecondOnMs,
                disconnectBlinkCount = disconnectBlinkCount,
                disconnectIntervalMs = disconnectIntervalMs,
            ),
        )
    }

    /** ضربه کوتاه روی کاشی: روشن/خاموش سریع. */
    fun onTileTap(context: Context): Boolean {
        val prefs = FlasherPrefs(context)
        val cur = prefs.load()
        val next = !cur.enabled
        prefs.save(cur.copy(enabled = next))
        return next
    }
}
