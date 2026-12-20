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
    @Volatile private var visibility: String = "unknown" // invisible|under_pressure|adapting|failed
    private var nativeReady = false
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
    )

    init {
        try {
            System.loadLibrary("ghost_core")
            nativeReady = true
            Log.i(tag, "native ghost_core loaded")
        } catch (t: Throwable) {
            nativeReady = false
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
            "iran_mobile" -> m.copy(
                iranianDecoyEnabled = true,
                iranianMorphing = true,
                iranianDecoyPercentage = 70,
                hybridDecoy = true,
                reality = true,
                utlsMimicry = true,
            )
            "iran_home" -> m.copy(
                decoyCdnEnabled = true,
                decoyCdnMode = "auto",
                hybridDecoy = true,
                iranianDecoyEnabled = true,
            )
            "restricted_wifi" -> m.copy(
                decoyCdnEnabled = true,
                fragmentation = true,
                reality = true,
                hybridDecoy = true,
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
        0 -> "تشخیص و وضعیت"
        1 -> "استتار نرم"
        2 -> "دسینک سخت"
        3 -> "شکل‌دهی آماری"
        4 -> "نردبان تطبیقی"
        else -> "مسیر جایگزین"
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

    /** تطبیق پویا وقتی DPI یاب یا شبکه فشار گزارش کند. */
    fun adapt(reason: String, suggestedIntensity: Int? = null) {
        if (!config.enabled || !running) return
        adaptCount.incrementAndGet()
        visibility = "adapting"
        suggestedIntensity?.let { setIntensity(it) }
        if (ladderLevel < 5 && (suggestedIntensity ?: 0) >= 70) {
            ladderLevel = (ladderLevel + 1).coerceAtMost(5)
        }
        Log.i(tag, "adapt reason=$reason ladder=$ladderLevel intensity=${config.intensity}")
        visibility = "under_pressure"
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
        val decoy = buildString {
            if (m.decoyCdnEnabled) append("CDN")
            if (m.iranianDecoyEnabled) {
                if (isNotEmpty()) append('+')
                append("اپ‌ایرانی")
            }
            if (isEmpty()) append("—")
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
            zeroCopyLevel = m.zeroCopyLevel,
            queueMode = m.fqCodelMode,
            nativeReady = nativeReady,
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
