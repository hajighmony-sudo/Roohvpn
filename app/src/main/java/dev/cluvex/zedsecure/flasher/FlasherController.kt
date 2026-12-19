package dev.cluvex.zedsecure.flasher

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Log
import dev.cluvex.zedsecure.domain.model.AppSettings

/** تنظیمات فلاشر؛ مقادیر پیش‌فرض و بازه‌ها مطابق ZX VPN. */
data class FlasherConfig(
    val enabled: Boolean = true,
    val connectFirstOnMs: Int = 500,
    val connectSecondOnMs: Int = 2500,
    val disconnectBlinkCount: Int = 3,
    val disconnectIntervalMs: Int = 140,
) {
    fun sanitized() = copy(
        connectFirstOnMs = connectFirstOnMs.coerceIn(100, 5000),
        connectSecondOnMs = connectSecondOnMs.coerceIn(100, 10000),
        disconnectBlinkCount = disconnectBlinkCount.coerceIn(1, 10),
        disconnectIntervalMs = disconnectIntervalMs.coerceIn(50, 1000),
    )
}

/** Map the dedicated Advanced-settings values to the Android flashlight controller. */
fun AppSettings.toFlasherConfig(): FlasherConfig = FlasherConfig(
    enabled = flasherEnabled,
    connectFirstOnMs = flasherConnectFirstOnMs,
    connectSecondOnMs = flasherConnectSecondOnMs,
    disconnectBlinkCount = flasherDisconnectBlinkCount,
    disconnectIntervalMs = flasherDisconnectIntervalMs,
).sanitized()

/** Optional fallback persistence for callers that do not supply AppSettings. */
class FlasherPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("roohvpn_flasher", Context.MODE_PRIVATE)

    fun load(): FlasherConfig {
        val d = FlasherConfig()
        return FlasherConfig(
            enabled = sp.getBoolean("enabled", d.enabled),
            connectFirstOnMs = sp.getInt("connectFirstOnMs", d.connectFirstOnMs),
            connectSecondOnMs = sp.getInt("connectSecondOnMs", d.connectSecondOnMs),
            disconnectBlinkCount = sp.getInt("disconnectBlinkCount", d.disconnectBlinkCount),
            disconnectIntervalMs = sp.getInt("disconnectIntervalMs", d.disconnectIntervalMs),
        ).sanitized()
    }

    fun save(c: FlasherConfig) {
        val s = c.sanitized()
        sp.edit()
            .putBoolean("enabled", s.enabled)
            .putInt("connectFirstOnMs", s.connectFirstOnMs)
            .putInt("connectSecondOnMs", s.connectSecondOnMs)
            .putInt("disconnectBlinkCount", s.disconnectBlinkCount)
            .putInt("disconnectIntervalMs", s.disconnectIntervalMs)
            .apply()
    }
}

/**
 * چراغ‌قوه را نشانگر وضعیت VPN می‌کند. فقط از API رسمی torch استفاده می‌کند:
 * دوربین باز نمی‌شود و مجوز CAMERA لازم نیست.
 *
 * - اتصال موفق (پس از دیده‌شدن ترافیک واقعی): دو پالس
 * - قطع دستی: چند چشمک
 * - قطع ناخواسته/خطا: بی‌صدا
 *
 * همه‌ی متدها blocking هستند؛ از thread پس‌زمینه صدا بزنید (نه Main).
 */
class FlasherController(
    context: Context,
    private val prefs: FlasherPrefs = FlasherPrefs(context),
    private val appSettings: (() -> AppSettings)? = null,
) {
    private fun currentConfig(): FlasherConfig = appSettings?.invoke()?.toFlasherConfig() ?: prefs.load()
    private val cm = context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    @Volatile private var cameraId: String? = null
    @Volatile private var connectedFired = false

    /** در شروع هر اتصال صدا بزنید تا فقط یک بار اعلام شود. */
    fun onTunnelStarting() { connectedFired = false }

    /** با هر نمونه‌ی ترافیک صدا بزنید؛ اولین بار که ترافیک > 0 شد پالس اتصال پخش می‌شود. */
    fun onTrafficObserved(downBytes: Long, upBytes: Long) {
        if (connectedFired || (downBytes <= 0L && upBytes <= 0L)) return
        connectedFired = true
        playConnected()
    }

    fun playConnected() {
        val c = currentConfig()
        if (!c.enabled) return
        runCatching {
            setTorch(true); Thread.sleep(c.connectFirstOnMs.toLong())
            setTorch(false); Thread.sleep(180)
            setTorch(true); Thread.sleep(c.connectSecondOnMs.toLong())
        }
        runCatching { setTorch(false) }
    }

    fun playManualDisconnect() {
        val c = currentConfig()
        if (!c.enabled) return
        runCatching {
            repeat(c.disconnectBlinkCount) {
                setTorch(true); Thread.sleep(c.disconnectIntervalMs.toLong())
                setTorch(false); Thread.sleep(c.disconnectIntervalMs.toLong())
            }
        }
        runCatching { setTorch(false) }
    }

    private fun setTorch(on: Boolean) {
        val mgr = cm ?: return
        try {
            val id = cameraId ?: mgr.cameraIdList.firstOrNull { cid ->
                mgr.getCameraCharacteristics(cid).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }?.also { cameraId = it } ?: return
            mgr.setTorchMode(id, on)
        } catch (t: Throwable) {
            Log.w("Flasher", "torch unavailable: ${t.message}")
        }
    }
}
