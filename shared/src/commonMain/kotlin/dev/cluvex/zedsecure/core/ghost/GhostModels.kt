package dev.cluvex.zedsecure.core.ghost

/**
 * INCONCLUSIVE is deliberately first so ordinal comparisons can never treat an
 * HTTP reachability probe as a confirmed DPI-severity result.
 */
enum class DpiLevel { INCONCLUSIVE, NONE, LOW, MEDIUM, HIGH, EXTREME }

enum class DpiType {
    REACHABILITY_ANOMALY,
    SNI_BLOCKING,
    TLS_FINGERPRINT,
    ACTIVE_PROBING,
    STATISTICAL,
    UDP_THROTTLE,
    PROTOCOL_SIGNATURE,
    UNKNOWN,
}

enum class VisibilityState { UNKNOWN, INVISIBLE, UNDER_PRESSURE, ADAPTING }

enum class GhostLayer(val level: Int, val titleFa: String) {
    DETECT(0, "تشخیص"),
    SOFT(1, "استتار نرم"),
    HARD(2, "دسینک سخت"),
    SHAPING(3, "شکل‌دهی"),
    LADDER(4, "نردبان"),
    FALLBACK(5, "مسیر جایگزین");

    companion object {
        fun fromLevel(n: Int): GhostLayer =
            entries.lastOrNull { it.level <= n } ?: SOFT
    }
}

data class GhostStatusAdvanced(
    val enabled: Boolean = false,
    val currentLayer: GhostLayer = GhostLayer.SOFT,
    val dpiLevel: DpiLevel = DpiLevel.INCONCLUSIVE,
    val dpiTypes: List<DpiType> = emptyList(),
    val lastCheckEpochMs: Long = 0L,
    val lastCheckIranTime: String = "",
    val visibility: VisibilityState = VisibilityState.UNKNOWN,
    val activeProfile: String = "auto",
    val successRatePercent: Int = 0,
    val message: String = "Ghost Mode خاموش",
    val trafficBeforeBytes: Long = 0L,
    val trafficAfterBytes: Long = 0L,
)

data class GhostHttpSample(
    val ok: Boolean,
    val code: Int,
    val latencyMs: Long,
    val bytesRead: Int,
    val bodyMs: Long,
    val error: String? = null,
)

data class GhostResolve(
    val ok: Boolean,
    val latencyMs: Long,
    val count: Int,
    val error: String? = null,
)

internal expect suspend fun ghostHttpSample(
    url: String,
    method: String,
    timeoutMs: Int,
    maxBytes: Int,
): GhostHttpSample

internal expect suspend fun ghostResolveHost(host: String): GhostResolve

fun formatIranTime(epochMs: Long): String {
    val t = epochMs + 3 * 3_600_000L + 30 * 60_000L
    if (t < 0) return "—"
    val days = t / 86_400_000L
    val hour = ((t / 3_600_000L) % 24).toInt()
    val min = ((t / 60_000L) % 60).toInt()
    val sec = ((t / 1000L) % 60).toInt()
    val (y, m, d) = civilFromDays(days)
    return "%04d-%02d-%02d %02d:%02d:%02d (به وقت ایران)".format(y, m, d, hour, min, sec)
}

private fun civilFromDays(daysSinceUnix: Long): Triple<Int, Int, Int> {
    var z = daysSinceUnix + 719468
    val era = if (z >= 0) z else z - 146096
    val doe = (era % 146097).toInt()
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    var y = yoe + (era / 146097).toInt() * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = mp + if (mp < 10) 3 else -9
    y += if (m <= 2) 1 else 0
    return Triple(y, m, d)
}
