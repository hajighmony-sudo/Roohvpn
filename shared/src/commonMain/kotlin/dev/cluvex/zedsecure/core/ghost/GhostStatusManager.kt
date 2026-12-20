package dev.cluvex.zedsecure.core.ghost

import dev.cluvex.zedsecure.platform.currentTimeMillis

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object GhostStatusManager {
    private val detector = GhostDpiDetector()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loopJob: Job? = null

    private var status: GhostStatusAdvanced = GhostStatusAdvanced()
    private var currentProfileId: String = "auto"
    private var currentLayer: GhostLayer = GhostLayer.SOFT
    private var lastCountryReport: GhostCountryNetProbe.CountryReport? = null
    private var lastDnsReport: GhostDnsHealth.Report? = null
    private var lastExitAdvice: GhostExitAdvisor.Advice? = null

    fun current(): GhostStatusAdvanced = status
    fun isRunning(): Boolean = status.enabled
    fun lastCountryReport(): GhostCountryNetProbe.CountryReport? = lastCountryReport
    fun lastDnsReport(): GhostDnsHealth.Report? = lastDnsReport
    fun lastExitAdvice(): GhostExitAdvisor.Advice? = lastExitAdvice

    suspend fun onEnabled(profileId: String = "auto") {
        currentProfileId = profileId
        currentLayer = GhostLayer.SOFT
        status = GhostStatusAdvanced(
            enabled = true,
            activeProfile = profileId,
            currentLayer = GhostLayer.SOFT,
            dpiLevel = DpiLevel.INCONCLUSIVE,
            visibility = VisibilityState.UNKNOWN,
            message = "GHOST روشن است؛ ارزیابی قطعی DPI در دسترس نیست.",
        )
        tick()
        startAutoTuneLoop()
    }

    fun onDisabled() {
        loopJob?.cancel()
        loopJob = null
        status = GhostStatusAdvanced(enabled = false, message = "Ghost Mode خاموش")
        currentLayer = GhostLayer.SOFT
    }

    private fun startAutoTuneLoop() {
        loopJob?.cancel()
        val profile = GhostLayerProfiles.get(currentProfileId)
        val intervalMs = profile.autoTuneIntervalSec.coerceIn(30, 60) * 1000L
        loopJob = scope.launch {
            while (isActive && status.enabled) {
                delay(intervalMs)
                if (status.enabled) runCatching { tick() }
            }
        }
    }

    suspend fun tick(): GhostStatusAdvanced {
        if (!status.enabled) return status
        val detection = detector.detect()
        val now = currentTimeMillis()
        val successful = detection.successfulProbeCount
        val total = detection.probes.size
        val successRate = if (total == 0) 0 else successful * 100 / total
        val message = when {
            total == 0 -> "داده‌ای برای ارزیابی دسترسی HTTP دریافت نشد؛ وضعیت DPI نامشخص است."
            detection.failedProbeCount == 0 ->
                "مقصدهای HTTP پاسخ دادند؛ این آزمون نبود DPI را اثبات نمی‌کند."
            else ->
                "${detection.failedProbeCount} مقصد HTTP پاسخ معتبر ندادند؛ علت از این آزمون قابل تعیین نیست."
        }

        // Never escalate the GHOST ladder from timeouts or HTTP response times alone.
        status = status.copy(
            enabled = true,
            currentLayer = currentLayer,
            dpiLevel = DpiLevel.INCONCLUSIVE,
            dpiTypes = detection.types,
            lastCheckEpochMs = now,
            lastCheckIranTime = formatIranTime(now),
            visibility = VisibilityState.UNKNOWN,
            activeProfile = currentProfileId,
            successRatePercent = successRate,
            message = message,
        )
        return status
    }

    suspend fun forceDetect(): GhostStatusAdvanced {
        val detection = detector.detect()
        val now = currentTimeMillis()
        val total = detection.probes.size
        val successRate = if (total == 0) 0 else detection.successfulProbeCount * 100 / total
        val message = when {
            total == 0 -> "آزمون HTTP داده‌ای برنگرداند؛ نوع و شدت DPI نامشخص است."
            detection.failedProbeCount == 0 ->
                "آزمون HTTP موفق بود؛ نبود DPI یا نوع آن قابل نتیجه‌گیری نیست."
            else ->
                "آزمون HTTP دارای خطای دسترسی بود؛ این خطا به‌تنهایی نشانهٔ DPI نیست."
        }
        status = status.copy(
            dpiLevel = DpiLevel.INCONCLUSIVE,
            dpiTypes = detection.types,
            lastCheckEpochMs = now,
            lastCheckIranTime = formatIranTime(now),
            visibility = VisibilityState.UNKNOWN,
            successRatePercent = successRate,
            message = message,
        )
        return status
    }

    suspend fun probeCountries(countryCodes: List<String> = emptyList()): GhostCountryNetProbe.CountryReport {
        val report = GhostCountryNetProbe.probe(countryCodes)
        lastCountryReport = report
        lastExitAdvice = GhostExitAdvisor.advise(report)
        if (status.enabled) {
            status = status.copy(
                message = report.summaryFa,
                lastCheckEpochMs = report.timestampMs,
                lastCheckIranTime = report.iranTime,
            )
        }
        return report
    }

    suspend fun checkDns(): GhostDnsHealth.Report {
        val report = GhostDnsHealth.check()
        lastDnsReport = report
        if (status.enabled) status = status.copy(message = report.summaryFa)
        return report
    }

    fun stealthPlan(): GhostStealthKit.DecoyPlan {
        val confirmedPressure = status.visibility == VisibilityState.UNDER_PRESSURE ||
            status.dpiLevel >= DpiLevel.MEDIUM
        return GhostStealthKit.planForLayer(currentLayer, confirmedPressure)
    }

    fun buildEngineHints(): Map<String, Any> {
        val profile = GhostLayerProfiles.get(currentProfileId)
        val hints = mutableMapOf<String, Any>()
        hints["current_layer"] = currentLayer.name
        hints["dpi_level"] = status.dpiLevel.name
        hints["dpi_status"] = "inconclusive"
        hints["profile"] = currentProfileId
        if (currentLayer.level >= GhostLayer.SOFT.level) {
            hints["reality"] = profile.useReality
            hints["utls"] = profile.useUTLS
            hints["utls_fingerprint"] = profile.uTLSFingerprint
            hints["xhttp"] = profile.useXHTTP
            hints["fragment"] = profile.fragmentClientHello
            hints["fragment_length"] = profile.fragmentLength
            hints["fragment_interval"] = profile.fragmentInterval
        }
        // The following profile fields remain descriptive only until a core-specific adapter exists.
        hints["desync_supported"] = false
        hints["fake_packets_supported"] = false
        hints["ttl_manipulation_supported"] = false
        hints["traffic_shaping_supported"] = false
        hints["kernel_zero_copy_supported"] = false
        hints["fq_codel_supported"] = false

        lastCountryReport?.bestCountryCode?.let { hints["best_exit_country"] = it }
        lastExitAdvice?.preferredCountryCodes?.let { hints["preferred_exits"] = it }
        val stealth = stealthPlan()
        hints["decoy_hosts"] = stealth.hosts
        hints["decoy_note"] = stealth.noteFa
        return hints
    }
}

data class GhostModSnapshot(
    val enabled: Boolean,
    val dpiFa: String,
    val tone: String,
    val layerFa: String,
    val iranTime: String,
    val message: String,
    val countrySummary: String?,
    val dnsSummary: String?,
    val exitAdvice: String?,
    val profileFa: String,
)

object GhostModHub {
    fun snapshot(): GhostModSnapshot {
        val s = GhostStatusManager.current()
        val dpiFa = when (s.dpiLevel) {
            DpiLevel.INCONCLUSIVE -> "نامشخص"
            DpiLevel.NONE -> "تأیید نشد"
            DpiLevel.LOW -> "کم"
            DpiLevel.MEDIUM -> "متوسط"
            DpiLevel.HIGH -> "زیاد"
            DpiLevel.EXTREME -> "بسیار زیاد"
        }
        val tone = when (s.visibility) {
            VisibilityState.UNKNOWN -> "idle"
            VisibilityState.INVISIBLE -> "green"
            VisibilityState.UNDER_PRESSURE -> "yellow"
            VisibilityState.ADAPTING -> "red"
        }
        return GhostModSnapshot(
            enabled = s.enabled,
            dpiFa = dpiFa,
            tone = if (!s.enabled && s.lastCheckEpochMs == 0L) "idle" else tone,
            layerFa = s.currentLayer.titleFa,
            iranTime = s.lastCheckIranTime,
            message = s.message,
            countrySummary = GhostStatusManager.lastCountryReport()?.summaryFa,
            dnsSummary = GhostStatusManager.lastDnsReport()?.summaryFa,
            exitAdvice = GhostStatusManager.lastExitAdvice()?.reasonFa,
            profileFa = GhostLayerProfiles.get(s.activeProfile).titleFa,
        )
    }

    suspend fun enable(profileId: String = "auto") = GhostStatusManager.onEnabled(profileId)
    fun disable() = GhostStatusManager.onDisabled()
    suspend fun testDpi() { GhostStatusManager.forceDetect() }
    suspend fun scanCountries(codes: List<String> = listOf("DE", "NL", "TR", "AE", "IR")) {
        GhostStatusManager.probeCountries(codes)
    }
    suspend fun checkDns() { GhostStatusManager.checkDns() }
}
