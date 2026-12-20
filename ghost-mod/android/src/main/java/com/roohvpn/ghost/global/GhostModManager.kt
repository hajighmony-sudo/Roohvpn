package com.roohvpn.ghost.global

import android.content.Context
import android.content.Intent
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.roohvpn.ghost.GhostModConfig
import com.roohvpn.ghost.GhostModEngine
import com.roohvpn.ghost.dpi.DpiYabEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * GHOST سراسری با روشن/خاموش صریح (الگوی ZX onEnabled/onDisabled).
 */
object GhostModManager {
    const val ACTION_GHOST_STATE_CHANGED = "com.roohvpn.ghost.STATE_CHANGED"
    const val EXTRA_ENABLED = "enabled"
    const val EXTRA_INTENSITY = "intensity"
    const val EXTRA_LEVEL = "level"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile private var engine: GhostModEngine? = null
    @Volatile private var dpiYab: DpiYabEngine? = null
    @Volatile private var zxBridge: ((enabled: Boolean, profileId: String) -> Unit)? = null

    private val _configFlow = MutableStateFlow(GhostModConfig())
    val configFlow: StateFlow<GhostModConfig> = _configFlow.asStateFlow()
    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    fun init(context: Context) {
        if (engine == null) engine = GhostModEngine(context.applicationContext)
        if (dpiYab == null) dpiYab = DpiYabEngine(context.applicationContext)
    }

    /** Optional: wire GhostZxStatusManager.onEnabled/onDisabled here. */
    fun setZxBridge(bridge: (enabled: Boolean, profileId: String) -> Unit) {
        zxBridge = bridge
    }

    fun getConfig(): GhostModConfig = engine?.getConfig() ?: GhostModConfig()
    fun isEnabled(): Boolean = getConfig().enabled

    /** Current GHOST intensity, exposed through the manager facade for UI/core adapters. */
    fun currentIntensity(): Int = getConfig().intensity

    /** Current normalized intensity level, exposed through the manager facade. */
    fun currentLevel(): String = getConfig().intensityLevel()

    fun shouldApplyAntiDpi(): Boolean = isEnabled() && (engine?.isRunning() == true)

    /**
     * Prepare GHOST for a connection without changing the user's selected settings.
     * Initialization is safe to repeat; the engine is started only when GHOST is enabled.
     */
    fun prepareForConnect(context: Context) {
        init(context)
        ensureEngineStarted(context)
    }

    fun setEnabled(context: Context, enabled: Boolean, profileId: String = "auto") {
        init(context)
        engine?.setEnabled(enabled)
        if (enabled) {
            engine?.start()
            zxBridge?.invoke(true, profileId)
            _isActive.value = true
        } else {
            engine?.stop()
            zxBridge?.invoke(false, profileId)
            _isActive.value = false
        }
        publish(context)
        refreshFlow()
    }

    fun setIntensity(context: Context, value: Int) {
        init(context)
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

    /** Run DPI یاب and optionally push suggested intensity into GHOST when enabled. */
    fun runDpiYab(context: Context, applySuggestionToGhost: Boolean = true, onDone: (DpiYabEngine.DpiYabReport) -> Unit) {
        init(context)
        val yab = dpiYab ?: return
        scope.launch(Dispatchers.IO) {
            val report = yab.runFullScan()
            if (applySuggestionToGhost && isEnabled() && !getConfig().intensityLock) {
                engine?.setIntensity(report.suggestedGhostIntensity)
                publish(context)
                refreshFlow()
            }
            launch(Dispatchers.Main) { onDone(report) }
        }
    }

    fun ensureEngineStarted(context: Context) {
        init(context)
        if (isEnabled()) {
            engine?.start()
            _isActive.value = engine?.isRunning() == true
        } else {
            _isActive.value = false
        }
        refreshFlow()
    }

    fun stopEngine(context: Context) {
        engine?.stop()
        _isActive.value = false
        zxBridge?.invoke(false, "auto")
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
