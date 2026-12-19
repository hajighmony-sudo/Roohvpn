package com.roohvpn.ghost.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.roohvpn.ghost.global.GhostModManager

/**
 * Hooks VpnService / tunnel lifecycle to GHOST state changes.
 */
object GhostAwareVpnHooks {
    private const val TAG = "GhostVpnHooks"

    fun register(context: Context, onGhostChanged: (enabled: Boolean, intensity: Int, level: String) -> Unit) {
        val filter = IntentFilter(GhostModManager.ACTION_GHOST_STATE_CHANGED)
        LocalBroadcastManager.getInstance(context).registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val enabled = intent.getBooleanExtra(GhostModManager.EXTRA_ENABLED, false)
                val intensity = intent.getIntExtra(GhostModManager.EXTRA_INTENSITY, 0)
                val level = intent.getStringExtra(GhostModManager.EXTRA_LEVEL) ?: "off"
                Log.i(TAG, "GHOST state changed enabled=$enabled intensity=$intensity level=$level")
                onGhostChanged(enabled, intensity, level)
            }
        }, filter)
    }

    /** Apply socket/queue hints when a tunnel FD/session starts (engine-specific). */
    fun onTunnelStarting(context: Context): Map<String, Any> {
        GhostModManager.init(context)
        if (!GhostModManager.isEnabled()) return emptyMap()
        val cfg = GhostModManager.getConfig()
        val m = cfg.manual
        return mapOf(
            "zero_copy_level" to m.zeroCopyLevel,
            "fq_codel_mode" to m.fqCodelMode,
            "tcp_nodelay" to m.tcpNodelay,
            "udp_batch_io" to m.udpBatchIo,
            "max_backlog_ms" to m.maxBacklogMs,
            "drop_policy" to m.dropPolicy,
            "intensity" to cfg.intensity,
            "level" to cfg.intensityLevel(),
        )
    }

    fun onTunnelStopped(context: Context) {
        Log.i(TAG, "tunnel stopped — GHOST session soft cleanup")
    }
}
