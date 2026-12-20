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
    private var consecutiveFailures: Int = 0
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
        consecutiveFailures = 0
        currentLayer = GhostLayer.SOFT
        status = GhostStatusAdvanced(
            enabled = true,
            activeProfile = profileId,
            currentLayer = GhostLayer.SOFT,
            visibility = VisibilityState.ADAPTING,
            message = "Ghost Mode در حال راه‌اندازی…",
        )
        tick()
        startAutoTuneLoop()
    }

    fun onDisabled() {
        loopJob?.cancel()
        loopJob = null
        status = GhostStatusAdvanced(enabled = false, message = "Ghost Mode خاموش")
        consecutiveFailures = 0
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
        val profile = GhostLayerProfiles.get(currentProfileId)
        val visibility = when {
            detection.level == DpiLevel.NONE -> VisibilityState.INVISIBLE
            detection.level <= DpiLevel.LOW -> VisibilityState.UNDER_PRESSURE
            else -> VisibilityState.ADAPTING
        }
        val action = if (detection.level >= DpiLevel.MEDIUM || consecutiveFailures >= 2) {
            currentLayer = GhostLayer.fromLevel((currentLayer.level + 1).coerceAtMost(profile.maxLayer.level))
            consecutiveFailures = 0
            "escalate"
        } else if (detection.level == DpiLevel.NONE) {
            consecutiveFailures = 0
            "stable"
        } else {
            consecutiveFailures++
            "retry"
        }
        val successRate = if (detection.probes.isEmpty()) 0
        else detection.probes.count { it.success && !it.resetDetected } * 100 / detection.probes.size
        val message = when {
            detection.level == DpiLevel.NONE -> "DPI تشخیص داده نشد · لایه ${currentLayer.titleFa}"
            action == "escalate" -> "تطبیق سطح · ${currentLayer.titleFa}"
            else -> "DPI: ${detection.level.name} · لایه ${currentLayer.titleFa}"
        }
        status = GhostStatusAdvanced(
            enabled = true,
            currentLayer = currentLayer,
            dpiLevel = detection.level,
            dpiTypes = detection.types,
            lastCheckEpochMs = now,
            lastCheckIranTime = formatIranTime(now),
            visibility = visibility,
            activeProfile = currentProfileId,
            successRatePercent = successRate,
            message = message,
            trafficBeforeBytes = status.trafficBeforeBytes,
            trafficAfterBytes = status.trafficAfterBytes,
        )
        return status
    }

    suspend fun forceDetect(): GhostStatusAdvanced {
        val detection = detector.detect()
        val now = currentTimeMillis()
        val visibility = when (detection.level) {
            DpiLevel.NONE -> VisibilityState.INVISIBLE
            DpiLevel.LOW -> VisibilityState.UNDER_PRESSURE
            else -> VisibilityState.ADAPTING
        }
        status = status.copy(
            dpiLevel = detection.level,
            dpiTypes = detection.types,
            lastCheckEpochMs = now,
            lastCheckIranTime = formatIranTime(now),
            visibility = visibility,
            successRatePercent = if (detection.probes.isEmpty()) 0
            else detection.probes.count { it.success } * 100 / detection.probes.size,
            message = "تست دستی · DPI: ${detection.level.name}",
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
        val under = status.visibility != VisibilityState.INVISIBLE || status.dpiLevel >= DpiLevel.MEDIUM
        return GhostStealthKit.planForLayer(currentLayer, under)
    }

    fun buildEngineHints(): Map<String, Any> {
        val profile = GhostLayerProfiles.get(currentProfileId)
        val hints = mutableMapOf<String, Any>()
        hints["current_layer"] = currentLayer.name
        hints["dpi_level"] = status.dpiLevel.name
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
        if (currentLayer.level >= GhostLayer.HARD.level) {
            hints["desync_mode"] = profile.desyncMode
            hints["fake_packets"] = profile.fakePackets
            hints["wrong_seq"] = profile.wrongSeq
            hints["wrong_chksum"] = profile.wrongChksum
            hints["ttl_trick"] = profile.ttlTrick
        }
        if (currentLayer.level >= GhostLayer.SHAPING.level) {
            hints["noise"] = profile.noiseEnabled
            hints["noise_bytes"] = profile.noiseBytes
            hints["padding"] = profile.paddingEnabled
            hints["traffic_shaping"] = profile.trafficShaping
        }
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
            DpiLevel.NONE -> "نیست"
            DpiLevel.LOW -> "کم"
            DpiLevel.MEDIUM -> "متوسط"
            DpiLevel.HIGH -> "سنگین"
            DpiLevel.EXTREME -> "فوق‌سنگین"
        }
        val tone = when (s.visibility) {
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
