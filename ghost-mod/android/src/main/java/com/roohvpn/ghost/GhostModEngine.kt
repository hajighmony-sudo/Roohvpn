package com.roohvpn.ghost

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log

/**
 * High-level facade for GHOST MOD.
 *
 * Automatic analysis uses coarse Android network hints only. It does not identify DPI,
 * packet loss, a mobile operator, or filtering technology. Only a concrete per-core
 * adapter may apply a setting to a running engine.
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
            Log.w(tag, "native core not loaded — Kotlin policy mode: ${t.message}")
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
        Log.i(
            tag,
            "session started; intensity=${config.intensity} level=${config.intensityLevel()} nativeReady=$nativeReady",
        )
        // Per-core adapters own actual configuration. No generic native packet engine is assumed.
    }

    fun stop() {
        Log.i(tag, "session stopped")
    }

    /**
     * Automatic mode offers a conservative intensity hint from coarse transport/bandwidth.
     * It never turns on Decoy, Morphing, Zero-Copy, batching, or kernel queue options.
     */
    fun runAutomaticAnalysis() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }

        val cellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val downstream = caps?.linkDownstreamBandwidthKbps ?: 0

        val suggestedIntensity = when {
            cellular -> maxOf(config.intensity, 50)
            wifi && downstream in 1 until 3_000 -> maxOf(config.intensity, 55)
            else -> config.intensity
        }.coerceIn(0, 100)

        config = config.copy(
            intensity = if (config.intensityLock) config.intensity else suggestedIntensity,
            mode = GhostModConfig.Mode.AUTOMATIC,
        )

        Log.i(
            tag,
            "automatic network hint complete; cellular=$cellular wifi=$wifi " +
                "downstreamKbps=$downstream intensity=${config.intensity}; " +
                "this is not DPI detection and does not enable unsupported features",
        )
    }
}
