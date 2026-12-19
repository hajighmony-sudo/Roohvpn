package com.roohvpn.ghost

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import android.util.Log

/**
 * High-level facade for GHOST MOD v2.2.
 * Holds config, runs automatic analysis, exposes start/stop for native core.
 */
class GhostModEngine(private val context: Context) {

    private val tag = "GhostModEngine"
    @Volatile private var config = GhostModConfig()
    private var nativeReady = false

    init {
        try {
            System.loadLibrary("ghost_core")
            nativeReady = true
            Log.i(tag, "native ghost_core loaded")
        } catch (t: Throwable) {
            nativeReady = false
            Log.w(tag, "native core not loaded — pure Kotlin policy mode: ${t.message}")
        }
    }

    fun getConfig(): GhostModConfig = config

    fun applyConfig(next: GhostModConfig) {
        config = next.copy(
            intensity = next.intensity.coerceIn(0, 100),
            manual = next.manual.copy(
                morphPercentage = next.manual.morphPercentage.coerceIn(0, 100),
                maxEphemeralTunnels = next.manual.maxEphemeralTunnels.coerceIn(0, 16),
                maxBacklogMs = next.manual.maxBacklogMs.coerceIn(10, 500),
                zeroCopyLevel = next.manual.zeroCopyLevel.lowercase()
                    .takeIf { it in setOf("auto", "off", "lean", "socket_hint", "kernel") } ?: "auto",
                fqCodelMode = next.manual.fqCodelMode.lowercase()
                    .takeIf { it in setOf("auto", "off", "userspace", "kernel_qdisc") } ?: "auto",
                dropPolicy = next.manual.dropPolicy.lowercase()
                    .takeIf { it in setOf("fifo", "fair", "codel_like") } ?: "codel_like",
            ),
        )
        Log.i(tag, "configuration synchronized enabled=${config.enabled} mode=${config.mode} intensity=${config.intensity}")
    }

    fun setEnabled(enabled: Boolean) {
        config = config.copy(enabled = enabled)
        Log.i(tag, "enabled=$enabled")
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
        if (!config.enabled) return
        Log.i(tag, "start intensity=${config.intensity} level=${config.intensityLevel()} zc=${config.manual.zeroCopyLevel}")
        // Native start is optional; only features with a concrete per-core adapter are applied.
    }

    fun stop() {
        Log.i(tag, "stop")
    }

    /**
     * Automatic mode: fill intensity / decoy / queue hints from network context.
     */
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
            )
        }
        if (wifi && downstream > 0 && downstream < 3_000) {
            // restricted / slow wifi — prefer CDN-style decoy path
            intensity = maxOf(intensity, 55)
            manual = manual.copy(decoyCdnEnabled = true, decoyCdnMode = "auto", hybridDecoy = true)
        }
        if (downstream >= 20_000) {
            manual = manual.copy(zeroCopyEnabled = true, zeroCopyLevel = "auto", udpBatchIo = true)
        }

        // Operator hint (best-effort)
        runCatching {
            val op = tm?.networkOperatorName?.lowercase().orEmpty()
            if (op.contains("mci") || op.contains("irancell") || op.contains("rightel") || op.contains("همراه") || op.contains("ایرانسل")) {
                manual = manual.copy(iranianMorphing = true, iranianDecoyEnabled = true, reality = true)
            }
        }

        if (!config.intensityLock) {
            config = config.copy(intensity = intensity.coerceIn(0, 100), manual = manual, mode = GhostModConfig.Mode.AUTOMATIC)
        } else {
            config = config.copy(manual = manual, mode = GhostModConfig.Mode.AUTOMATIC)
        }
        Log.i(tag, "auto analysis done intensity=${config.intensity} cellular=$cellular wifi=$wifi")
    }
}
