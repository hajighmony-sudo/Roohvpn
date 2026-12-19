package com.roohvpn.ghost

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import android.util.Log
import com.roohvpn.ghost.integration.GhostEngineInterceptor
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Working GHOST MOD engine v2.3 — policy for ALL cores + live plan builder.
 */
class GhostModEngine(private val context: Context) {

    private val tag = "GhostModEngine"
    @Volatile private var config = GhostModConfig()
    @Volatile private var running = false
    private var nativeReady = false
    private val activeEngineIds = CopyOnWriteArrayList<String>()

    data class LiveStatus(
        val enabled: Boolean,
        val running: Boolean,
        val intensity: Int,
        val level: String,
        val mode: String,
        val activeEngines: List<String>,
        val decoySummary: String,
        val zeroCopyLevel: String,
        val queueMode: String,
        val nativeReady: Boolean,
    )

    init {
        try {
            System.loadLibrary("ghost_core")
            nativeReady = true
            Log.i(tag, "native ghost_core loaded")
        } catch (t: Throwable) {
            nativeReady = false
            Log.w(tag, "Kotlin policy mode (no native): ${t.message}")
        }
    }

    fun getConfig(): GhostModConfig = config
    fun isRunning(): Boolean = running && config.enabled

    fun setEnabled(enabled: Boolean) {
        config = config.copy(enabled = enabled)
        if (!enabled) stop()
    }

    fun setIntensity(value: Int) {
        if (config.intensityLock) return
        config = config.copy(intensity = value.coerceIn(0, 100))
    }

    fun setMode(mode: GhostModConfig.Mode) {
        config = config.copy(mode = mode)
    }

    fun updateManual(manual: GhostModConfig.Manual) {
        config = config.copy(manual = manual)
    }

    fun start() {
        if (!config.enabled) {
            Log.w(tag, "start ignored — disabled")
            return
        }
        if (config.mode == GhostModConfig.Mode.AUTOMATIC) {
            runAutomaticAnalysis()
        }
        running = true
        Log.i(tag, "ENGINE START level=${config.intensityLevel()} intensity=${config.intensity} native=$nativeReady")
    }

    fun stop() {
        running = false
        activeEngineIds.clear()
        Log.i(tag, "ENGINE STOP")
    }

    /** Register engines participating in this VPN session (xray, sing-box, aether, …). */
    fun bindEngines(engineIds: List<String>) {
        activeEngineIds.clear()
        activeEngineIds.addAll(engineIds.distinct())
        Log.i(tag, "bound engines: $activeEngineIds")
    }

    /** Build extras map for one engine — GHOST applies to ALL cores the same policy surface. */
    fun buildPlanForEngine(engineId: String): Map<String, Any> {
        if (!config.enabled || !running) return emptyMap()
        val base = GhostEngineInterceptor.interceptOutbound(engineId).toMutableMap()
        base["engine_id"] = engineId
        base["ghost_running"] = true
        // Aether-specific tunnel flags
        if (engineId.contains("aether", ignoreCase = true)) {
            base["aether_tunnel_pass_through"] = true
            base["aether_apply_decoy"] = config.manual.decoyCdnEnabled || config.manual.hybridDecoy
            base["aether_apply_iranian_decoy"] = config.manual.iranianDecoyEnabled
            base["aether_queue_hints"] = true
        }
        return base
    }

    /** Apply policy snapshot for every bound engine (or provided list). */
    fun applyToAllEngines(engineIds: List<String> = activeEngineIds.toList()): Map<String, Map<String, Any>> {
        if (!config.enabled) return emptyMap()
        if (!running) start()
        val ids = if (engineIds.isEmpty()) {
            listOf("xray", "sing-box", "aether", "wireguard", "default")
        } else engineIds
        bindEngines(ids)
        return ids.associateWith { buildPlanForEngine(it) }
    }

    fun liveStatus(): LiveStatus {
        val m = config.manual
        val decoy = buildString {
            if (m.decoyCdnEnabled) append("CDN")
            if (m.iranianDecoyEnabled) {
                if (isNotEmpty()) append('+')
                append("اپ‌ایرانی")
            }
            if (isEmpty()) append("—")
        }
        return LiveStatus(
            enabled = config.enabled,
            running = running,
            intensity = config.intensity,
            level = config.intensityLevel(),
            mode = config.mode.name,
            activeEngines = activeEngineIds.toList(),
            decoySummary = decoy,
            zeroCopyLevel = m.zeroCopyLevel,
            queueMode = m.fqCodelMode,
            nativeReady = nativeReady,
        )
    }

    fun runAutomaticAnalysis() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val net = cm?.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

        val cellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val downstream = caps?.linkDownstreamBandwidthKbps ?: 0

        var intensity = config.intensity
        var manual = config.manual

        if (cellular) {
            intensity = maxOf(intensity, 50)
            manual = manual.copy(
                iranianDecoyEnabled = true,
                iranianDecoyPercentage = maxOf(manual.iranianDecoyPercentage, 60),
                hybridDecoy = true,
                iranianMorphing = true,
            )
        }
        if (wifi && downstream > 0 && downstream < 3_000) {
            intensity = maxOf(intensity, 55)
            manual = manual.copy(decoyCdnEnabled = true, decoyCdnMode = "auto", hybridDecoy = true)
        }
        if (downstream >= 20_000) {
            manual = manual.copy(zeroCopyEnabled = true, zeroCopyLevel = "auto", udpBatchIo = true)
        }
        runCatching {
            val op = tm?.networkOperatorName?.lowercase().orEmpty()
            if (listOf("mci", "irancell", "rightel", "همراه", "ایرانسل", "رایتل").any { it in op }) {
                manual = manual.copy(iranianMorphing = true, iranianDecoyEnabled = true, reality = true)
            }
        }

        config = if (config.intensityLock) {
            config.copy(manual = manual, mode = GhostModConfig.Mode.AUTOMATIC)
        } else {
            config.copy(intensity = intensity.coerceIn(0, 100), manual = manual, mode = GhostModConfig.Mode.AUTOMATIC)
        }
        Log.i(tag, "auto analysis intensity=${config.intensity} cellular=$cellular wifi=$wifi")
    }
}
