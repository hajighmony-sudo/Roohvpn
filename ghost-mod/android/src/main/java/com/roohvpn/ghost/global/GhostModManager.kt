package com.roohvpn.ghost.global

import android.content.Context
import android.content.Intent
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.roohvpn.ghost.GhostModConfig
import com.roohvpn.ghost.GhostModEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Global singleton — GHOST affects entire app and all engines. */
object GhostModManager {
    const val ACTION_GHOST_STATE_CHANGED = "com.roohvpn.ghost.STATE_CHANGED"
    const val EXTRA_ENABLED = "enabled"
    const val EXTRA_INTENSITY = "intensity"
    const val EXTRA_LEVEL = "level"

    @Volatile private var engine: GhostModEngine? = null
    private val _configFlow = MutableStateFlow(GhostModConfig())
    val configFlow: StateFlow<GhostModConfig> = _configFlow.asStateFlow()
    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    fun init(context: Context) {
        if (engine == null) engine = GhostModEngine(context.applicationContext)
    }

    fun getConfig(): GhostModConfig = engine?.getConfig() ?: GhostModConfig()
    fun isEnabled(): Boolean = getConfig().enabled
    fun currentIntensity(): Int = getConfig().intensity
    fun currentLevel(): String = getConfig().intensityLevel()
    fun shouldApplyAntiDpi(): Boolean = isEnabled()

    fun setEnabled(context: Context, enabled: Boolean) {
        engine?.setEnabled(enabled)
        _isActive.value = enabled
        if (enabled) ensureEngineStarted(context) else stopEngine(context)
        publish(context)
        refreshFlow()
    }

    fun setIntensity(context: Context, value: Int) {
        engine?.setIntensity(value)
        publish(context)
        refreshFlow()
    }

    fun runAutoAnalysis(context: Context) {
        init(context)
        engine?.runAutomaticAnalysis()
        publish(context)
        refreshFlow()
    }

    fun ensureEngineStarted(context: Context) {
        init(context)
        if (isEnabled()) engine?.start()
        _isActive.value = isEnabled() && (engine?.isRunning() == true)
        refreshFlow()
    }

    fun stopEngine(context: Context) {
        engine?.stop()
        _isActive.value = false
        publish(context)
        refreshFlow()
    }

    fun applyToAllEngines(context: Context, engineIds: List<String>): Map<String, Map<String, Any>> {
        init(context)
        ensureEngineStarted(context)
        return engine?.applyToAllEngines(engineIds) ?: emptyMap()
    }

    fun liveStatus(): GhostModEngine.LiveStatus? = engine?.liveStatus()

    fun getEngineHints(): EngineHints {
        val cfg = getConfig()
        if (!cfg.enabled) return EngineHints.none()
        val m = cfg.manual
        return EngineHints(
            forceReality = m.reality,
            forceUtls = m.utlsMimicry,
            utlsFingerprint = m.utlsFingerprint,
            enableVision = m.xtlsVision,
            enableFragmentation = m.fragmentation,
            enableIranianMorph = m.iranianMorphing,
            morphPercentage = m.morphPercentage,
            enableDecoy = m.decoyTraffic || m.iranianDecoyEnabled || m.decoyCdnEnabled,
            enableCovertChannel = m.covertChannel,
            ephemeralTunnels = m.ephemeralEnabled,
            maxEphemeral = m.maxEphemeralTunnels,
            doubleHop = m.doubleHop,
            intensity = cfg.intensity,
            level = cfg.intensityLevel(),
        )
    }

    private fun publish(context: Context) {
        val cfg = getConfig()
        LocalBroadcastManager.getInstance(context).sendBroadcast(
            Intent(ACTION_GHOST_STATE_CHANGED).apply {
                putExtra(EXTRA_ENABLED, cfg.enabled)
                putExtra(EXTRA_INTENSITY, cfg.intensity)
                putExtra(EXTRA_LEVEL, cfg.intensityLevel())
            },
        )
    }

    private fun refreshFlow() {
        engine?.let { _configFlow.value = it.getConfig() }
    }

    data class EngineHints(
        val forceReality: Boolean = false,
        val forceUtls: Boolean = false,
        val utlsFingerprint: String = "chrome",
        val enableVision: Boolean = false,
        val enableFragmentation: Boolean = false,
        val enableIranianMorph: Boolean = false,
        val morphPercentage: Int = 0,
        val enableDecoy: Boolean = false,
        val enableCovertChannel: Boolean = false,
        val ephemeralTunnels: Boolean = false,
        val maxEphemeral: Int = 0,
        val doubleHop: Boolean = false,
        val intensity: Int = 0,
        val level: String = "off",
    ) {
        companion object {
            fun none() = EngineHints()
        }
    }
}
