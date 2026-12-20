package com.roohvpn.ghost

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import android.util.Log
import com.roohvpn.ghost.integration.GhostEngineInterceptor
import java.util.concurrent.CopyOnWriteArrayList

/**
 * موتور GHOST v3 — نزدیک الگوی ZX VPN:
 * روشن/خاموش · پروفایل · نردبان لایه · hints همه هسته‌ها · وضعیت زنده.
 */
class GhostModEngine(private val context: Context) {

    private val tag = "GhostModEngine"
    @Volatile private var config = GhostModConfig()
    @Volatile private var running = false
    @Volatile private var profileId: String = "auto"
    @Volatile private var ladderLevel: Int = 0
    private var nativeReady = false
    private val activeEngineIds = CopyOnWriteArrayList<String>()

    data class LiveStatus(
        val enabled: Boolean,
        val running: Boolean,
        val profileId: String,
        val intensity: Int,
        val level: String,
        val mode: String,
        val ladderLevel: Int,
        val ladderTitleFa: String,
        val activeEngines: List<String>,
        val decoySummary: String,
        val zeroCopyLevel: String,
        val queueMode: String,
        val visibilityFa: String,
        val nativeReady: Boolean,
    )

    private val ladderTitles = listOf(
        "تشخیص و وضعیت",
        "استتار نرم",
        "دسینک سخت",
        "شکل‌دهی آماری",
        "نردبان تطبیقی",
        "مسیر جایگزین",
    )

    init {
        try {
            System.loadLibrary("ghost_core")
            nativeReady = true
        } catch (_: Throwable) {
            nativeReady = false
        }
    }

    fun getConfig(): GhostModConfig = config
    fun isRunning(): Boolean = running && config.enabled
    fun profileId(): String = profileId

    fun setEnabled(enabled: Boolean) {
        config = config.copy(enabled = enabled)
        if (!enabled) stop()
    }

    fun setIntensity(value: Int) {
        if (config.intensityLock) return
        config = config.copy(intensity = value.coerceIn(0, 100))
        ladderLevel = intensityToLadder(config.intensity)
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
        var m = config.manual
        when (id) {
            "iran_mobile" -> m = m.copy(
                iranianDecoyEnabled = true,
                iranianMorphing = true,
                hybridDecoy = true,
                iranianDecoyPercentage = 70,
                reality = true,
                utlsMimicry = true,
            )
            "iran_home" -> m = m.copy(
                decoyCdnEnabled = true,
                hybridDecoy = true,
                fragmentation = true,
                reality = true,
            )
            "restricted_wifi" -> m = m.copy(
                decoyCdnEnabled = true,
                decoyCdnMode = "auto",
                hybridDecoy = true,
                doubleHop = true,
                fragmentation = true,
            )
            else -> { /* auto: keep / analysis fills */ }
        }
        config = config.copy(manual = m)
    }

    private fun intensityToLadder(i: Int): Int = when (i) {
        in 0..20 -> 0
        in 21..35 -> 1
        in 36..50 -> 2
        in 51..70 -> 3
        in 71..85 -> 4
        else -> 5
    }

    fun start() {
        if (!config.enabled) return
        if (config.mode == GhostModConfig.Mode.AUTOMATIC) runAutomaticAnalysis()
        ladderLevel = intensityToLadder(config.intensity)
        running = true
        Log.i(tag, "GHOST START profile=$profileId ladder=$ladderLevel intensity=${config.intensity}")
    }

    fun stop() {
        running = false
        activeEngineIds.clear()
        ladderLevel = 0
        Log.i(tag, "GHOST STOP")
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
        base["ghost_ladder_title"] = ladderTitles.getOrElse(ladderLevel) { "—" }
        // لایه‌های ZX-مانند به‌صورت flag
        base["layer_detection"] = ladderLevel >= 0
        base["layer_soft"] = ladderLevel >= 1
        base["layer_hard"] = ladderLevel >= 2
        base["layer_shaping"] = ladderLevel >= 3
        base["layer_adaptive"] = ladderLevel >= 4
        base["layer_fallback"] = ladderLevel >= 5
        if (engineId.contains("aether", ignoreCase = true)) {
            base["aether_tunnel_pass_through"] = true
            base["aether_apply_decoy"] = config.manual.decoyCdnEnabled || config.manual.hybridDecoy
            base["aether_apply_iranian_decoy"] = config.manual.iranianDecoyEnabled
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
        val visibility = when {
            !config.enabled || !running -> "خاموش"
            ladderLevel >= 5 -> "مسیر جایگزین"
            ladderLevel >= 3 -> "در حال استتار قوی"
            ladderLevel >= 1 -> "استتار فعال"
            else -> "فقط پایش"
        }
        return LiveStatus(
            enabled = config.enabled,
            running = running,
            profileId = profileId,
            intensity = config.intensity,
            level = config.intensityLevel(),
            mode = config.mode.name,
            ladderLevel = ladderLevel,
            ladderTitleFa = ladderTitles.getOrElse(ladderLevel) { "—" },
            activeEngines = activeEngineIds.toList(),
            decoySummary = decoy,
            zeroCopyLevel = m.zeroCopyLevel,
            queueMode = m.fqCodelMode,
            visibilityFa = visibility,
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
        var profile = profileId

        if (cellular) {
            intensity = maxOf(intensity, 50)
            profile = if (profile == "auto") "iran_mobile" else profile
            manual = manual.copy(
                iranianDecoyEnabled = true,
                iranianDecoyPercentage = maxOf(manual.iranianDecoyPercentage, 60),
                hybridDecoy = true,
                iranianMorphing = true,
            )
        }
        if (wifi && downstream > 0 && downstream < 3_000) {
            intensity = maxOf(intensity, 55)
            profile = if (profile == "auto") "restricted_wifi" else profile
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

        profileId = profile
        config = if (config.intensityLock) {
            config.copy(manual = manual, mode = GhostModConfig.Mode.AUTOMATIC)
        } else {
            config.copy(
                intensity = intensity.coerceIn(0, 100),
                manual = manual,
                mode = GhostModConfig.Mode.AUTOMATIC,
            )
        }
        ladderLevel = intensityToLadder(config.intensity)
        Log.i(tag, "auto profile=$profileId intensity=${config.intensity} ladder=$ladderLevel")
    }
}
