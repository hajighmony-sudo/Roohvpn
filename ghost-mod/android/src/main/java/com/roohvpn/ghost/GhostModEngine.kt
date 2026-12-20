package com.roohvpn.ghost

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.roohvpn.ghost.integration.GhostEngineInterceptor
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * موتور GHOST MOD v3 — نظم‌یافته، چندلایه، شبیه الگوی وضعیت ZX.
 * کار واقعی سیاست: start/stop، پروفایل، نردبان، plan برای همه هسته‌ها.
 */
class GhostModEngine(private val context: Context) {

    private val tag = "GhostModEngine"
    @Volatile private var config = GhostModConfig()
    @Volatile private var running = false
    @Volatile private var ladderLevel: Int = 0
    @Volatile private var profileId: String = "auto"
    @Volatile private var visibility: String = "unknown"
    private var nativeLibraryLoaded = false
    private val activeEngineIds = CopyOnWriteArrayList<String>()
    private val sessionStartMs = AtomicLong(0)
    private val adaptCount = AtomicLong(0)
    @Volatile private var networkAssessment: String = "not_assessed"

    data class LiveStatus(
        val enabled: Boolean,
        val running: Boolean,
        val intensity: Int,
        val level: String,
        val mode: String,
        val profileId: String,
        val ladderLevel: Int,
        val ladderTitleFa: String,
        val visibility: String,
        val activeEngines: List<String>,
        val decoySummary: String,
        val zeroCopyLevel: String,
        val queueMode: String,
        val nativeReady: Boolean,
        val sessionAgeSec: Long,
        val adaptCount: Long,
        val networkAssessment: String = "not_assessed",
        /** Library load state only; it does not mean native GHOST packet hooks are active. */
        val nativeLibraryLoaded: Boolean = false,
    )

    init {
        try {
            System.loadLibrary("ghost_core")
            nativeLibraryLoaded = true
            Log.i(tag, "native ghost_core library loaded; no native GHOST adapter is wired yet")
        } catch (t: Throwable) {
            nativeLibraryLoaded = false
            Log.w(tag, "policy-only mode: ${t.message}")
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
        syncLadderFromIntensity()
    }

    fun setMode(mode: GhostModConfig.Mode) {
        config = config.copy(mode = mode)
    }

    fun updateManual(manual: GhostModConfig.Manual) {
        config = config.copy(manual = manual)
    }

    fun setProfile(id: String) {
        profileId = id.ifBlank { "auto" }
        applyProfileDefaults(profileId)
    }

    /** پروفایل‌های شبیه ZX: auto / iran_mobile / iran_home / restricted_wifi */
    private fun applyProfileDefaults(id: String) {
        val m = config.manual
        val next = when (id) {
            // Legacy profile labels may select supported TLS options only.
            // Decoy/morph/forced-Reality flags have no generic GHOST runtime adapter.
            "iran_mobile" -> m.copy(
                fragmentation = true,
                utlsMimicry = true,
            )
            "iran_home" -> m.copy(
                fragmentation = true,
                utlsMimicry = true,
            )
            "restricted_wifi" -> m.copy(
                fragmentation = true,
                utlsMimicry = true,
            )
            else -> m
        }
        config = config.copy(manual = next)
    }

    private fun syncLadderFromIntensity() {
        ladderLevel = when (config.intensity) {
            in 0..15 -> 0
            in 16..35 -> 1
            in 36..55 -> 2
            in 56..75 -> 3
            in 76..90 -> 4
            else -> 5
        }
    }

    private fun ladderTitleFa(level: Int): String = when (level) {
        0 -> "سطح پایه"
        1 -> "سطح تنظیم ۱"
        2 -> "سطح تنظیم ۲"
        3 -> "سطح تنظیم ۳"
        4 -> "سطح تنظیم ۴"
        else -> "حداکثر سطح تنظیمات"
    }

    fun start() {
        if (!config.enabled) {
            Log.w(tag, "start ignored — disabled")
            return
        }
        if (config.mode == GhostModConfig.Mode.AUTOMATIC) runAutomaticAnalysis()
        syncLadderFromIntensity()
        running = true
        // No DPI detector currently supplies confirmed visibility evidence.
        visibility = "unknown"
        sessionStartMs.set(System.currentTimeMillis())
        Log.i(tag, "START profile=$profileId ladder=$ladderLevel intensity=${config.intensity}")
    }

    fun stop() {
        running = false
        activeEngineIds.clear()
        visibility = "unknown"
        Log.i(tag, "STOP")
    }

    /**
     * Records an explicit policy adjustment. It does not mark the network as
     * under DPI pressure; no confirmed DPI evidence is currently available.
     */
    fun adapt(reason: String, suggestedIntensity: Int? = null) {
        if (!config.enabled || !running) return
        adaptCount.incrementAndGet()
        suggestedIntensity?.takeIf { !config.intensityLock }?.let { setIntensity(it) }
        visibility = "unknown"
        Log.i(
            tag,
            "policy adjustment reason=$reason ladder=$ladderLevel intensity=${config.intensity}; dpi=unknown",
        )
    }

    fun bindEngines(engineIds: List<String>) {
        activeEngineIds.clear()
        activeEngineIds.addAll(engineIds.distinct())
    }

    fun buildPlanForEngine(engineId: String): Map<String, Any> {
        if (!config.enabled || !running) return emptyMap()
        val base = GhostEngineInterceptor.interceptOutbound(engineId).toMutableMap()
        base["engine_id"] = engineId
        base["ghost_running"] = true
        base["ghost_profile"] = profileId
        base["ghost_ladder"] = ladderLevel
        base["ghost_visibility"] = visibility
        if (engineId.contains("aether", ignoreCase = true)) {
            // Aether receives supported changes through AetherGhostAdapter in StartPlanner.
            // These values are session metadata only, not native decoy/queue instructions.
            base["aether_tunnel_pass_through"] = true
            base["aether_adapter_required"] = true
            base["aether_ladder"] = ladderLevel
        }
        return base
    }

    fun applyToAllEngines(engineIds: List<String> = activeEngineIds.toList()): Map<String, Map<String, Any>> {
        if (!config.enabled) return emptyMap()
        if (!running) start()
        val ids = engineIds.ifEmpty { listOf("xray", "sing-box", "aether", "wireguard", "default") }
        bindEngines(ids)
        return ids.associateWith { buildPlanForEngine(it) }
    }

    fun liveStatus(): LiveStatus {
        val m = config.manual
        val requestedDecoys = buildList {
            if (m.decoyCdnEnabled) add("CDN")
            if (m.iranianDecoyEnabled || m.iranianMorphing) add("مورفینگ منطقه‌ای")
            if (m.hybridDecoy) add("Hybrid")
        }
        val decoy = if (requestedDecoys.isEmpty()) {
            "خاموش"
        } else {
            requestedDecoys.joinToString(" + ") + " (در این نسخه اجرا نمی‌شود)"
        }
        val age = if (sessionStartMs.get() == 0L) 0L else (System.currentTimeMillis() - sessionStartMs.get()) / 1000
        return LiveStatus(
            enabled = config.enabled,
            running = running,
            intensity = config.intensity,
            level = config.intensityLevel(),
            mode = config.mode.name,
            profileId = profileId,
            ladderLevel = ladderLevel,
            ladderTitleFa = ladderTitleFa(ladderLevel),
            visibility = visibility,
            activeEngines = activeEngineIds.toList(),
            decoySummary = decoy,
            zeroCopyLevel = if (m.zeroCopyEnabled) "requested_not_supported" else "off",
            queueMode = if (m.fqCodelEnabled) "requested_not_supported" else "off",
            nativeReady = false,
            nativeLibraryLoaded = nativeLibraryLoaded,
            sessionAgeSec = age,
            adaptCount = adaptCount.get(),
            networkAssessment = networkAssessment,
        )
    }

    /**
     * Automatic mode records coarse, non-identifying link conditions only.
     * It never assumes that every cellular user is in a particular country/operator
     * and never enables decoy, morphing, zero-copy or queue features without a
     * core-specific implementation.
     */
    fun runAutomaticAnalysis() {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = manager?.activeNetwork
        val capabilities = network?.let { manager.getNetworkCapabilities(it) }

        val networkType = when {
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "wifi"
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "cellular"
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "ethernet"
            else -> "unknown"
        }
        val validated = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val metered = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true
        val downstream = capabilities?.linkDownstreamBandwidthKbps?.coerceAtLeast(0) ?: 0
        val upstream = capabilities?.linkUpstreamBandwidthKbps?.coerceAtLeast(0) ?: 0

        networkAssessment = "type=$networkType; validated=$validated; metered=$metered; " +
            "downstreamKbps=$downstream; upstreamKbps=$upstream"

        // Preserve the user's explicit intensity and manual settings. A bandwidth estimate
        // is not a DPI signal and is not sufficient evidence for changing anti-filter policy.
        config = config.copy(mode = GhostModConfig.Mode.AUTOMATIC)
        syncLadderFromIntensity()
        Log.i(tag, "auto assessment $networkAssessment; profile=$profileId intensity=${config.intensity}")
    }
}
