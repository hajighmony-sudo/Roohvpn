package com.roohvpn.ghost.connect

import android.content.Context
import com.roohvpn.aether.AetherGhostBridge
import com.roohvpn.ghost.global.GhostModManager

/**
 * خط لوله کامل Connect برای اپ اصلی.
 * یک بار از دکمه اتصال صدا زده شود.
 */
object ConnectPipeline {

    data class Result(
        val plan: GhostConnectInterceptor.ConnectionPlan,
        val aetherMap: Map<String, Any>,
        val allEngines: Map<String, Map<String, Any>>,
    )

    fun run(
        context: Context,
        engineIds: List<String> = listOf("xray", "sing-box", "aether", "default"),
    ): Result {
        GhostModManager.init(context)
        val plan = GhostConnectInterceptor.onConnectPressed(context, engineIds)
        val aetherExtras = plan.perEngineExtras["aether"] ?: plan.engineExtras
        val aetherMap = AetherGhostBridge.buildAetherPlan(aetherExtras)
        return Result(plan = plan, aetherMap = aetherMap, allEngines = plan.perEngineExtras)
    }

    fun onDisconnect(context: Context) {
        GhostConnectInterceptor.onDisconnectPressed(context)
    }
}
