package com.roohvpn.ghost.connect

import android.content.Context
import android.util.Log
import com.roohvpn.ghost.GhostModConfig
import com.roohvpn.ghost.global.GhostModManager

/**
 * Runs on Connect — applies GHOST to ALL engines/tunnels in the session.
 */
object GhostConnectInterceptor {
    private const val TAG = "GhostConnect"

    fun onConnectPressed(
        context: Context,
        engineIds: List<String> = listOf("xray", "sing-box", "aether", "default"),
    ): ConnectionPlan {
        Log.i(TAG, "Connect — GHOST multi-engine path")
        GhostModManager.init(context)
        val cfg = GhostModManager.getConfig()
        if (!cfg.enabled) return ConnectionPlan.plain()

        if (cfg.mode == GhostModConfig.Mode.AUTOMATIC) {
            GhostModManager.runAutoAnalysis(context)
        }

        // Start engine so plans are live
        GhostModManager.ensureEngineStarted(context)

        val perEngine = GhostModManager.applyToAllEngines(context, engineIds)
        val hints = GhostModManager.getEngineHints()
        val primary = perEngine.values.firstOrNull().orEmpty()

        Log.i(TAG, "GHOST ACTIVE engines=${perEngine.keys} level=${hints.level}")

        return ConnectionPlan(
            ghostActive = true,
            intensity = hints.intensity,
            level = hints.level,
            engineExtras = primary,
            perEngineExtras = perEngine,
            // Kernel/ephemeral/decoy/morph operations remain off until a real per-core runtime exists.
            applyKernelAssist = false,
            spawnEphemeral = false,
            maxEphemeral = 0,
            enableCovert = false,
            enableDecoy = false,
            morphPercentage = 0,
            aetherTunnelPassThrough = true,
        )
    }

    fun onDisconnectPressed(context: Context) {
        Log.i(TAG, "Disconnect — GHOST stop")
        GhostModManager.stopEngine(context)
    }

    data class ConnectionPlan(
        val ghostActive: Boolean,
        val intensity: Int = 0,
        val level: String = "off",
        val engineExtras: Map<String, Any> = emptyMap(),
        val perEngineExtras: Map<String, Map<String, Any>> = emptyMap(),
        val applyKernelAssist: Boolean = false,
        val spawnEphemeral: Boolean = false,
        val maxEphemeral: Int = 0,
        val enableCovert: Boolean = false,
        val enableDecoy: Boolean = false,
        val morphPercentage: Int = 0,
        val aetherTunnelPassThrough: Boolean = false,
    ) {
        companion object {
            fun plain() = ConnectionPlan(ghostActive = false)
        }
    }
}
