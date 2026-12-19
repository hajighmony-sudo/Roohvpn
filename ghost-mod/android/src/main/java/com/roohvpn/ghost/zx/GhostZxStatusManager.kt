package com.roohvpn.ghost.zx

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** برنامه‌ی ترافیک پوششی چندفروشنده؛ فقط «پیشنهاد» می‌سازد و خودش ترافیکی نمی‌فرستد. */
object GhostZxStealthKit {
    data class DecoyPlan(val hosts: List<String>, val userAgents: List<String>, val paddingBytes: IntRange, val interRequestJitterMs: IntRange, val parallel: Int, val noteFa: String)

    private val decoyHosts = listOf(
        "www.digikala.com", "www.aparat.com", "www.varzesh3.com", "www.microsoft.com", "www.apple.com",
        "www.samsung.com", "www.sony.com", "www.hetzner.com", "www.bbc.co.uk", "www.yandex.ru",
    )
    private val userAgents = listOf(
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.3 Safari/605.1.15",
        "Mozilla/5.0 (X11; Linux x86_64; rv:122.0) Gecko/20100101 Firefox/122.0",
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36",
    )

    fun planForLayer(layer: GhostLayer, underPressure: Boolean): DecoyPlan {
        val count = when {
            underPressure || layer.level >= GhostLayer.HARD.level -> 6
            layer.level >= GhostLayer.SOFT.level -> 4
            else -> 2
        }
        return DecoyPlan(
            decoyHosts.shuffled().take(count), userAgents.shuffled().take(3),
            if (underPressure) 32..256 else 8..96,
            if (underPressure) 15..80 else 40..160,
            if (underPressure) 3 else 2,
            if (underPressure) "نویز سنگین چندفروشنده" else "نویز سبک چندفروشنده",
        )
    }
}

/**
 * مدیر داشبورد وضعیت زنده. مستقل از GhostModManager است؛
 * خروجی [buildEngineHints] اختیاری است و هیچ چیزی از GHOST MOD موجود را تغییر نمی‌دهد.
 */
object GhostZxStatusManager {
    private val detector = GhostZxDpiDetector()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loopJob: Job? = null

    @Volatile private var status = GhostZxStatus()
    @Volatile private var currentProfileId = "auto"
    @Volatile private var consecutiveFailures = 0
    @Volatile private var currentLayer = GhostLayer.SOFT
    @Volatile private var lastCountryReport: GhostZxCountryProbe.CountryReport? = null
    @Volatile private var lastDnsReport: GhostZxDnsHealth.Report? = null
    @Volatile private var lastExitAdvice: GhostZxExitAdvisor.Advice? = null
    @Volatile private var observedDownloadBytes = 0L
    @Volatile private var observedUploadBytes = 0L

    fun current(): GhostZxStatus = status
    fun lastCountryReport() = lastCountryReport
    fun lastDnsReport() = lastDnsReport
    fun lastExitAdvice() = lastExitAdvice

    suspend fun onEnabled(profileId: String = "auto") {
        currentProfileId = profileId
        consecutiveFailures = 0
        currentLayer = GhostLayer.SOFT
        observedDownloadBytes = 0L
        observedUploadBytes = 0L
        status = GhostZxStatus(
            enabled = true,
            activeProfile = profileId,
            visibility = VisibilityState.ADAPTING,
            message = "Ghost Mode در حال راه‌اندازی…",
        )
        tick()
        startAutoTuneLoop()
    }

    fun onDisabled() {
        loopJob?.cancel(); loopJob = null
        status = status.copy(enabled = false, message = "Ghost Mode خاموش")
        consecutiveFailures = 0
        currentLayer = GhostLayer.SOFT
    }

    private fun startAutoTuneLoop() {
        loopJob?.cancel()
        val ms = GhostZxLayerProfiles.get(currentProfileId).autoTuneIntervalSec.coerceIn(30, 60) * 1000L
        loopJob = scope.launch {
            while (isActive && status.enabled) {
                delay(ms)
                if (status.enabled) runCatching { tick() }
            }
        }
    }

    /**
     * Receives byte deltas measured by the VPN service itself. This is observational only:
     * GHOST does not generate, duplicate, or modify user traffic.
     */
    @Synchronized
    fun recordTunnelTraffic(downloadDeltaBytes: Long, uploadDeltaBytes: Long) {
        if (!status.enabled || (downloadDeltaBytes <= 0L && uploadDeltaBytes <= 0L)) return
        observedDownloadBytes += downloadDeltaBytes.coerceAtLeast(0L)
        observedUploadBytes += uploadDeltaBytes.coerceAtLeast(0L)
        status = status.copy(
            observedDownloadBytes = observedDownloadBytes,
            observedUploadBytes = observedUploadBytes,
            lastTunnelTrafficEpochMs = System.currentTimeMillis(),
        )
    }

    suspend fun tick(): GhostZxStatus {
        if (!status.enabled) return status
        val d = detector.detect()
        val now = System.currentTimeMillis()
        val profile = GhostZxLayerProfiles.get(currentProfileId)
        val visibility = when (d.level) {
            DpiLevel.NONE -> VisibilityState.INVISIBLE
            DpiLevel.LOW -> VisibilityState.UNDER_PRESSURE
            else -> VisibilityState.ADAPTING
        }
        var escalated = false
        if (d.level >= DpiLevel.MEDIUM || consecutiveFailures >= 2) {
            currentLayer = GhostLayer.fromLevel((currentLayer.level + 1).coerceAtMost(profile.maxLayer.level))
            consecutiveFailures = 0
            escalated = true
        } else if (d.level == DpiLevel.NONE) consecutiveFailures = 0 else consecutiveFailures++

        val rate = if (d.probes.isEmpty()) 0 else d.probes.count { it.success && !it.resetDetected } * 100 / d.probes.size
        status = status.copy(
            enabled = true, currentLayer = currentLayer, dpiLevel = d.level, dpiTypes = d.types,
            lastCheckEpochMs = now, lastCheckIranTime = ghostZxIranTime(now), visibility = visibility,
            activeProfile = currentProfileId, successRatePercent = rate,
            message = when {
                d.level == DpiLevel.NONE -> "DPI تشخیص داده نشد • لایه ${currentLayer.titleFa}"
                escalated -> "تطبیق سطح • رفتن به ${currentLayer.titleFa}"
                else -> "وضعیت: ${d.level.name} • لایه فعال: ${currentLayer.titleFa}"
            },
        )
        return status
    }

    suspend fun forceDetect(): GhostZxStatus {
        val d = detector.detect()
        val now = System.currentTimeMillis()
        status = status.copy(
            dpiLevel = d.level, dpiTypes = d.types, lastCheckEpochMs = now, lastCheckIranTime = ghostZxIranTime(now),
            visibility = when (d.level) { DpiLevel.NONE -> VisibilityState.INVISIBLE; DpiLevel.LOW -> VisibilityState.UNDER_PRESSURE; else -> VisibilityState.ADAPTING },
            successRatePercent = if (d.probes.isEmpty()) 0 else d.probes.count { it.success } * 100 / d.probes.size,
            message = "تست دستی انجام شد • سطح DPI: ${d.level.name}",
        )
        return status
    }

    suspend fun probeCountries(codes: List<String> = emptyList()): GhostZxCountryProbe.CountryReport {
        val r = GhostZxCountryProbe.probe(codes)
        lastCountryReport = r
        lastExitAdvice = GhostZxExitAdvisor.advise(r)
        if (status.enabled) status = status.copy(message = "اسکن کشور: ${r.summaryFa}", lastCheckEpochMs = r.timestampMs, lastCheckIranTime = r.iranTime)
        return r
    }

    suspend fun checkDns(): GhostZxDnsHealth.Report {
        val r = GhostZxDnsHealth.check()
        lastDnsReport = r
        if (status.enabled) status = status.copy(message = r.summaryFa)
        return r
    }

    fun stealthPlan(): GhostZxStealthKit.DecoyPlan {
        val pressure = status.visibility == VisibilityState.UNDER_PRESSURE || status.visibility == VisibilityState.ADAPTING || status.dpiLevel >= DpiLevel.MEDIUM
        return GhostZxStealthKit.planForLayer(currentLayer, pressure)
    }

    fun buildEngineHints(): Map<String, Any> {
        val p = GhostZxLayerProfiles.get(currentProfileId)
        val h = mutableMapOf<String, Any>("current_layer" to currentLayer.name, "dpi_level" to status.dpiLevel.name, "profile" to currentProfileId)
        if (currentLayer.level >= GhostLayer.SOFT.level) {
            h["reality"] = p.useReality; h["utls"] = p.useUTLS; h["utls_fingerprint"] = p.uTLSFingerprint
            h["xhttp"] = p.useXHTTP; h["fragment"] = p.fragmentClientHello
            h["fragment_length"] = p.fragmentLength; h["fragment_interval"] = p.fragmentInterval
        }
        if (currentLayer.level >= GhostLayer.HARD.level) {
            h["desync_mode"] = p.desyncMode; h["fake_packets"] = p.fakePackets
            h["wrong_seq"] = p.wrongSeq; h["wrong_chksum"] = p.wrongChksum; h["ttl_trick"] = p.ttlTrick
        }
        if (currentLayer.level >= GhostLayer.SHAPING.level) {
            h["noise"] = p.noiseEnabled; h["noise_bytes"] = p.noiseBytes
            h["padding"] = p.paddingEnabled; h["traffic_shaping"] = p.trafficShaping
        }
        lastCountryReport?.bestCountryCode?.let { h["best_exit_country"] = it }
        lastExitAdvice?.preferredCountryCodes?.let { h["preferred_exits"] = it }
        val s = stealthPlan()
        h["decoy_hosts"] = s.hosts; h["decoy_parallel"] = s.parallel
        return h
    }
}
