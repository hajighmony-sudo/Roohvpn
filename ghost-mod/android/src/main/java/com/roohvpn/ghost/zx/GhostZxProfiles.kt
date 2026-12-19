package com.roohvpn.ghost.zx

object GhostZxLayerProfiles {
    val all = listOf("auto", "iran_mobile", "iran_home", "russia", "china", "custom")

    data class LayerConfig(
        val profileId: String,
        val maxLayer: GhostLayer,
        val autoTuneIntervalSec: Int,
        val useReality: Boolean = true,
        val useUTLS: Boolean = true,
        val uTLSFingerprint: String = "chrome",
        val useXHTTP: Boolean = true,
        val fragmentClientHello: Boolean = true,
        val fragmentLength: String = "50-100",
        val fragmentInterval: String = "10-20",
        val desyncMode: String = "fake,multisplit",
        val fakePackets: Int = 4,
        val wrongSeq: Boolean = true,
        val wrongChksum: Boolean = false,
        val ttlTrick: Boolean = true,
        val noiseEnabled: Boolean = true,
        val noiseBytes: Int = 4,
        val paddingEnabled: Boolean = true,
        val trafficShaping: Boolean = true,
    )

    fun get(profileId: String): LayerConfig = when (profileId) {
        "iran_mobile" -> LayerConfig("iran_mobile", GhostLayer.FALLBACK, 35, fragmentLength = "40-80", fragmentInterval = "8-15", desyncMode = "fake,multisplit,disorder", fakePackets = 6, ttlTrick = true)
        "iran_home" -> LayerConfig("iran_home", GhostLayer.LADDER, 50, fragmentLength = "50-120", fragmentInterval = "10-25", desyncMode = "fake,multisplit", fakePackets = 4, ttlTrick = false)
        "russia" -> LayerConfig("russia", GhostLayer.FALLBACK, 40, desyncMode = "fake,multisplit,disorder", fakePackets = 8, wrongChksum = true, ttlTrick = true)
        "china" -> LayerConfig("china", GhostLayer.FALLBACK, 30, fragmentLength = "30-70", desyncMode = "fake,multisplit,hostfakesplit", fakePackets = 10, ttlTrick = true)
        "custom" -> LayerConfig("custom", GhostLayer.FALLBACK, 45)
        else -> LayerConfig("auto", GhostLayer.FALLBACK, 45, desyncMode = "fake,multisplit,disorder", fakePackets = 6)
    }
}

enum class GhostZxStrategy {
    Balanced, Aggressive, MaxNoise, CellularStealth, Ironclad, Auto;

    companion object {
        fun fromRaw(raw: String?): GhostZxStrategy = when (raw?.trim()?.lowercase()) {
            "balanced" -> Balanced
            "aggressive" -> Aggressive
            "max", "maxnoise", "max_noise" -> MaxNoise
            "cellular", "cellularstealth", "stealth" -> CellularStealth
            "ironclad", "extreme", "hard" -> Ironclad
            else -> Auto
        }
    }
}

data class GhostZxStrategyProfile(
    val strategy: GhostZxStrategy,
    val profiles: String,
    val volumePercent: Int,
    val intervalSeconds: Int,
    val burst: Boolean,
    val burstIntensity: Int,
    val parallel: Int,
    val multiphase: Boolean,
    val disorder: Boolean,
    val fakeFlood: Boolean,
    val multiApp: Boolean,
)

object GhostZxStrategyResolver {
    fun resolve(
        requested: GhostZxStrategy,
        networkIsCellular: Boolean,
        networkIsWifi: Boolean,
        underPressure: Boolean,
    ): GhostZxStrategyProfile {
        val effective = if (requested != GhostZxStrategy.Auto) requested else when {
            underPressure && networkIsWifi -> GhostZxStrategy.Ironclad
            underPressure && networkIsCellular -> GhostZxStrategy.MaxNoise
            networkIsCellular -> GhostZxStrategy.CellularStealth
            networkIsWifi -> GhostZxStrategy.Aggressive
            underPressure -> GhostZxStrategy.MaxNoise
            else -> GhostZxStrategy.Balanced
        }
        return profileFor(effective, underPressure)
    }

    private fun p(s: GhostZxStrategy, apps: String, vol: Int, interval: Int, burstI: Int, par: Int) =
        GhostZxStrategyProfile(s, apps, vol, interval, true, burstI, par, true, true, true, true)

    private fun profileFor(s: GhostZxStrategy, u: Boolean): GhostZxStrategyProfile = when (s) {
        GhostZxStrategy.Balanced -> p(s, "rubika,neshan,digikala,snapp,aparat", if (u) 62 else 48, if (u) 7 else 11, if (u) 3 else 2, 2)
        GhostZxStrategy.Aggressive -> p(s, "rubika,digikala,neshan,snapp,aparat,balad,generic", if (u) 72 else 58, if (u) 5 else 8, if (u) 4 else 3, if (u) 3 else 2)
        GhostZxStrategy.MaxNoise -> p(s, "rubika,digikala,neshan,snapp,aparat,balad,torob,generic", if (u) 80 else 68, if (u) 4 else 6, 5, 4)
        GhostZxStrategy.CellularStealth -> p(
            s,
            if (u) "rubika,neshan,snapp,digikala,aparat,balad,generic" else "rubika,neshan,snapp,digikala,aparat",
            if (u) 64 else 50, if (u) 6 else 10, if (u) 4 else 2, if (u) 3 else 2,
        )
        GhostZxStrategy.Ironclad -> p(s, "rubika,digikala,neshan,snapp,aparat,balad,torob,generic", if (u) 88 else 78, if (u) 3 else 5, 5, 4)
        GhostZxStrategy.Auto -> profileFor(GhostZxStrategy.Balanced, u)
    }
}
