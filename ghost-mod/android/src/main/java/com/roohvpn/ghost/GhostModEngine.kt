package com.roohvpn.ghost

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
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
        visibility = "invisible"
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
            base["aether_tunnel_pass_through"] = true
            base["aether_apply_decoy"] = config.manual.decoyCdnEnabled || config.manual.hybridDecoy
            base["aether_apply_iranian_decoy"] = config.manual.iranianDecoyEnabled
            base["aether_queue_hints"] = true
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
        var prof = profileId

        if (cellular) {
            intensity = maxOf(intensity, 50)
            prof = if (prof == "auto") "iran_mobile" else prof
            manual = manual.copy(
                iranianDecoyEnabled = true,
                iranianDecoyPercentage = maxOf(manual.iranianDecoyPercentage, 60),
                hybridDecoy = true,
                iranianMorphing = true,
            )
        }
        if (wifi && downstream in 1 until 3_000) {
            intensity = maxOf(intensity, 55)
            prof = if (prof == "auto") "restricted_wifi" else prof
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

        profileId = prof
        config = if (config.intensityLock) {
            config.copy(manual = manual, mode = GhostModConfig.Mode.AUTOMATIC)
        } else {
            config.copy(intensity = intensity.coerceIn(0, 100), manual = manual, mode = GhostModConfig.Mode.AUTOMATIC)
        }
        syncLadderFromIntensity()
        Log.i(tag, "auto profile=$profileId intensity=${config.intensity} ladder=$ladderLevel")
    }
}
