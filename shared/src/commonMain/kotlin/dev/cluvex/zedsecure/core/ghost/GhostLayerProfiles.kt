package dev.cluvex.zedsecure.core.ghost

object GhostLayerProfiles {
    data class LayerConfig(
        val id: String,
        val titleFa: String,
        val autoTuneIntervalSec: Int,
        val maxLayer: GhostLayer,
        val useReality: Boolean,
        val useUTLS: Boolean,
        val uTLSFingerprint: String,
        val useXHTTP: Boolean,
        val fragmentClientHello: Boolean,
        val fragmentLength: String,
        val fragmentInterval: String,
        val desyncMode: String,
        val fakePackets: Int,
        val wrongSeq: Boolean,
        val wrongChksum: Boolean,
        val ttlTrick: Boolean,
        val noiseEnabled: Boolean,
        val noiseBytes: Int,
        val paddingEnabled: Boolean,
        val trafficShaping: Boolean,
    )

    private fun cfg(
        id: String,
        titleFa: String,
        interval: Int,
        max: GhostLayer,
        heavy: Boolean,
    ) = LayerConfig(
        id = id,
        titleFa = titleFa,
        autoTuneIntervalSec = interval,
        maxLayer = max,
        useReality = true,
        useUTLS = true,
        uTLSFingerprint = if (heavy) "firefox" else "chrome",
        useXHTTP = true,
        fragmentClientHello = true,
        fragmentLength = if (heavy) "10-30" else "50-100",
        fragmentInterval = if (heavy) "10-20" else "10-40",
        desyncMode = if (heavy) "fake,multisplit" else "fake",
        fakePackets = if (heavy) 6 else 2,
        wrongSeq = heavy,
        wrongChksum = heavy,
        ttlTrick = heavy,
        noiseEnabled = true,
        noiseBytes = if (heavy) 256 else 64,
        paddingEnabled = true,
        trafficShaping = heavy,
    )

    private val all = listOf(
        cfg("iran_mobile", "ایران موبایل", 35, GhostLayer.FALLBACK, true),
        cfg("iran_home", "ایران خانگی", 45, GhostLayer.FALLBACK, true),
        cfg("russia", "روسیه", 40, GhostLayer.FALLBACK, true),
        cfg("china", "چین", 30, GhostLayer.FALLBACK, true),
        cfg("auto", "خودکار", 45, GhostLayer.FALLBACK, false),
        cfg("custom", "سفارشی", 45, GhostLayer.SHAPING, false),
    ).associateBy { it.id }

    fun get(id: String): LayerConfig = all[id.lowercase()] ?: all.getValue("auto")

    fun ids(): List<String> = all.keys.toList()
}
