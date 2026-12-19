package com.roohvpn.ghost.global

import android.content.Context
import android.content.Intent
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.roohvpn.ghost.GhostModConfig
import com.roohvpn.ghost.GhostModEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Global singleton — GHOST MOD affects the entire application.
 * VpnService, engines, routing and UI must query this manager.
 */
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

    fun setEnabled(context: Context, enabled: Boolean) {
        engine?.setEnabled(enabled)
        _isActive.value = enabled
        if (enabled) engine?.start() else engine?.stop()
        publish(context)
        refreshFlow()
    }

    fun setIntensity(context: Context, value: Int) {
        engine?.setIntensity(value)
        publish(context)
        refreshFlow()
    }

    fun runAutoAnalysis(context: Context) {
        engine?.runAutomaticAnalysis()
        publish(context)
        refreshFlow()
    }

    fun shouldApplyAntiDpi(): Boolean = isEnabled()

    fun getEngineHints(): EngineHints {
        val cfg = getConfig()
        if (!cfg.enabled) return EngineHints.none()
        return EngineHints(
            forceReality = cfg.manual.reality,
            forceUtls = cfg.manual.utlsMimicry,
            utlsFingerprint = cfg.manual.utlsFingerprint,
            enableVision = cfg.manual.xtlsVision,
            enableFragmentation = cfg.manual.fragmentation,
            enableIranianMorph = cfg.manual.iranianMorphing,
            morphPercentage = cfg.manual.morphPercentage,
            enableDecoy = cfg.manual.decoyTraffic,
            enableCovertChannel = cfg.manual.covertChannel,
            ephemeralTunnels = cfg.manual.ephemeralEnabled,
            maxEphemeral = cfg.manual.maxEphemeralTunnels,
            doubleHop = cfg.manual.doubleHop,
            intensity = cfg.intensity,
            level = cfg.intensityLevel()
        )
    }

    private fun publish(context: Context) {
        val cfg = getConfig()
        val intent = Intent(ACTION_GHOST_STATE_CHANGED).apply {
            putExtra(EXTRA_ENABLED, cfg.enabled)
            putExtra(EXTRA_INTENSITY, cfg.intensity)
            putExtra(EXTRA_LEVEL, cfg.intensityLevel())
        }
        LocalBroadcastManager.getInstance(context).sendBroadcast(intent)
    }

    private fun refreshFlow() { engine?.let { _configFlow.value = it.getConfig() } }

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
        val level: String = "off"
    ) {
        companion object { fun none() = EngineHints() }
    }
}
