package com.roohvpn.ghost

/**
 * GHOST MOD config v2.2 — anti-DPI, Decoy, Iranian apps, zero-copy, FQ-CoDel queue.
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
        val ttlFakePackets: Boolean = true,
        val desynchronization: Boolean = true,
        val utlsMimicry: Boolean = true,
        val utlsFingerprint: String = "chrome",
        val reality: Boolean = true,
        val xtlsVision: Boolean = true,
        val protocolWrapping: Boolean = true,
        val junkShape: Boolean = true,
        val doubleHop: Boolean = false,
        val iranianMorphing: Boolean = true,
        val morphPercentage: Int = 70,
        val morphServices: List<String> = listOf("rubika", "digikala", "neshan", "torob", "shad"),
        val decoyTraffic: Boolean = true,
        val covertChannel: Boolean = true,
        val ephemeralEnabled: Boolean = true,
        val maxEphemeralTunnels: Int = 4,
        val decoyCdnEnabled: Boolean = false,
        val decoyCdnMode: String = "auto",
        val decoyCdnAddress: String = "",
        val decoyCdnServerName: String = "",
        val iranianDecoyEnabled: Boolean = true,
        val iranianDecoyApps: List<String> = listOf(
            "rubika", "digikala", "neshan", "torob", "shad", "snapp", "divar"
        ),
        val iranianDecoyPercentage: Int = 65,
        val iranianDecoyDepth: String = "medium",
        val hybridDecoy: Boolean = true,
        val zeroCopyEnabled: Boolean = true,
        val zeroCopyLevel: String = "auto",
        val fqCodelEnabled: Boolean = true,
        val fqCodelMode: String = "auto",
        val tcpNodelay: Boolean = true,
        val udpBatchIo: Boolean = true,
        val maxBacklogMs: Int = 50,
        val dropPolicy: String = "codel_like",
    )
}
