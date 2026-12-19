package com.roohvpn.ghost

/**
 * GHOST MOD configuration. Unsupported native features default to off until a real
 * adapter and end-to-end test are shipped for the selected core.
 */
data class GhostModConfig(
    val enabled: Boolean = false,
    val mode: Mode = Mode.AUTOMATIC,
    val intensity: Int = 55,
    val intensityLock: Boolean = false,
    val manual: Manual = Manual(),
) {
    enum class Mode { MANUAL, AUTOMATIC }

    fun intensityLevel(): String = when (intensity.coerceIn(0, 100)) {
        in 0..35 -> "low"
        in 36..70 -> "medium"
        else -> "high"
    }

    data class Manual(
        val fragmentation: Boolean = true,
        val ttlFakePackets: Boolean = false,
        val desynchronization: Boolean = false,
        val utlsMimicry: Boolean = true,
        val utlsFingerprint: String = "chrome",
        val reality: Boolean = false,
        val xtlsVision: Boolean = false,
        val protocolWrapping: Boolean = false,
        val junkShape: Boolean = false,
        val doubleHop: Boolean = false,
        val iranianMorphing: Boolean = false,
        val morphPercentage: Int = 0,
        val morphServices: List<String> = listOf("rubika", "digikala", "neshan", "torob", "shad"),
        val decoyTraffic: Boolean = false,
        val covertChannel: Boolean = false,
        val ephemeralEnabled: Boolean = false,
        val maxEphemeralTunnels: Int = 0,
        val decoyCdnEnabled: Boolean = false,
        val decoyCdnMode: String = "auto",
        val decoyCdnAddress: String = "",
        val decoyCdnServerName: String = "",
        val iranianDecoyEnabled: Boolean = false,
        val iranianDecoyApps: List<String> = listOf(
            "rubika", "digikala", "neshan", "torob", "shad", "snapp", "divar"
        ),
        val iranianDecoyPercentage: Int = 0,
        val iranianDecoyDepth: String = "medium",
        val hybridDecoy: Boolean = false,
        val zeroCopyEnabled: Boolean = false,
        val zeroCopyLevel: String = "auto",
        val fqCodelEnabled: Boolean = false,
        val fqCodelMode: String = "auto",
        val tcpNodelay: Boolean = false,
        val udpBatchIo: Boolean = false,
        val maxBacklogMs: Int = 50,
        val dropPolicy: String = "codel_like",
    )
}
