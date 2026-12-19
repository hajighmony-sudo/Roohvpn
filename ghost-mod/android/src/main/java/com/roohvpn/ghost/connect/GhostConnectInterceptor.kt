package com.roohvpn.ghost.connect

import android.content.Context
import android.util.Log
import com.roohvpn.ghost.GhostModConfig
import com.roohvpn.ghost.global.GhostModManager
import com.roohvpn.ghost.integration.GhostEngineInterceptor

/**
 * Runs automatically when the user presses the main Connect button.
 * Applies GHOST MOD to ALL tunnels and traffic for that session.
 */
object GhostConnectInterceptor {
    private const val TAG = "GhostConnect"

    fun onConnectPressed(context: Context): ConnectionPlan {
        Log.i(TAG, "Connect pressed – evaluating GHOST MOD")
        GhostModManager.init(context)
        val cfg = GhostModManager.getConfig()

        if (!cfg.enabled) return ConnectionPlan.plain()

        if (cfg.mode == GhostModConfig.Mode.AUTOMATIC) {
            GhostModManager.runAutoAnalysis(context)
        }

        val hints = GhostModManager.getEngineHints()
        val extras = GhostEngineInterceptor.interceptOutbound("main-connect")

        Log.i(TAG, "GHOST ACTIVE on Connect level=${hints.level} intensity=${hints.intensity}")

        return ConnectionPlan(
            ghostActive = true,
            intensity = hints.intensity,
            level = hints.level,
            engineExtras = extras,
            applyKernelAssist = hints.intensity >= 40,
            spawnEphemeral = hints.ephemeralTunnels,
            maxEphemeral = hints.maxEphemeral,
            enableCovert = hints.enableCovertChannel,
            enableDecoy = hints.enableDecoy,
            morphPercentage = hints.morphPercentage
        )
    }

    fun onDisconnectPressed(context: Context) {
        Log.i(TAG, "Disconnect – GHOST session cleanup")
    }

    data class ConnectionPlan(
        val ghostActive: Boolean,
        val intensity: Int = 0,
        val level: String = "off",
        val engineExtras: Map<String, Any> = emptyMap(),
        val applyKernelAssist: Boolean = false,
        val spawnEphemeral: Boolean = false,
        val maxEphemeral: Int = 0,
        val enableCovert: Boolean = false,
        val enableDecoy: Boolean = false,
        val morphPercentage: Int = 0
    ) {
        companion object { fun plain() = ConnectionPlan(ghostActive = false) }
    }
}
