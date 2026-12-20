package dev.cluvex.zedsecure.core.aether

import android.content.Context
import android.net.NetworkCapabilities
import android.os.Build
import dev.cluvex.zedsecure.core.UnderlyingNetwork

/**
 * Privacy-preserving Aether Smart decision engine.
 *
 * It reads only Android's coarse underlay capabilities: transport, metered/roaming state,
 * validation state and estimated link bandwidth. It never reads SIM identifiers, phone number,
 * IMSI, ICCID, contacts, location or carrier-account data.
 *
 * Aether Smart owns its own Aether profile and never delegates internal Psiphon/Tor modes to
 * the application's standalone PsiphonController or TorController.
 */
object AetherSmartAdvisor {

    enum class Access { WIFI, CELLULAR, ETHERNET, OTHER, OFFLINE }

    private const val MAX_SNI_FALLBACKS = 2
    private const val MAX_PROFILE_FALLBACKS = 6
    private const val DUAL_CARRIER_RECOVERY_DOWNSTREAM_KBPS = 1_500
    private const val DUAL_CARRIER_RECOVERY_UPSTREAM_KBPS = 400
    private const val SINGLE_CARRIER_RECOVERY_DOWNSTREAM_KBPS = 10_000
    private const val SINGLE_CARRIER_RECOVERY_UPSTREAM_KBPS = 3_000

    enum class CarrierPath {
        PURE,
        PSIPHON,
        TOR,
        /** Both internal Aether carriers run together; the app-facing TUN path is Psiphon. */
        PSIPHON_TOR,
    }

    data class Assessment(
        val access: Access,
        val metered: Boolean,
        val downstreamKbps: Int,
        val upstreamKbps: Int,
        val recommendedProtocol: AetherProtocol,
        val recommendedTransport: AetherTransport,
        val recommendedScanMode: AetherScanMode,
        val recommendedCarrier: CarrierPath,
        val preferIranianSni: Boolean,
        val enableFragment: Boolean,
        val obfuscation: String?,
        val reason: String,
        val hasInternet: Boolean = true,
        val internetValidated: Boolean = true,
        val captivePortal: Boolean = false,
        val roaming: Boolean = false,
    )

    fun assess(context: Context): Assessment {
        val physical = UnderlyingNetwork.bestAvailable(context) ?: return offline()
        return assess(physical.second)
    }

    fun assess(capabilities: NetworkCapabilities?): Assessment {
        if (capabilities == null) return offline()

        val access = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Access.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Access.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Access.ETHERNET
            else -> Access.OTHER
        }
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val captivePortal = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
        val roaming = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            access == Access.CELLULAR &&
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING)
        val metered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) || roaming

        return recommendFull(
            access = access,
            metered = metered,
            downstreamKbps = capabilities.linkDownstreamBandwidthKbps.coerceAtLeast(0),
            upstreamKbps = capabilities.linkUpstreamBandwidthKbps.coerceAtLeast(0),
            hasInternet = hasInternet,
            internetValidated = validated,
            captivePortal = captivePortal,
            roaming = roaming,
        )
    }

    fun createProfile(context: Context, listenPort: Int = 10819): AetherProfile {
        return createProfileFromAssessment(context, assess(context), listenPort)
    }

    fun createProfile(
        context: Context,
        capabilities: NetworkCapabilities?,
        listenPort: Int = 10819,
    ): AetherProfile {
        return createProfileFromAssessment(context, assess(capabilities), listenPort)
    }

    fun createProfile(
        context: Context,
        assessment: Assessment,
        listenPort: Int = 10819,
    ): AetherProfile = createProfileFromAssessment(context, assessment, listenPort)

    fun startBlockReason(assessment: Assessment): String? = when {
        !assessment.hasInternet || assessment.access == Access.OFFLINE ->
            "Aether Smart needs an active Internet connection. Connect to Wi-Fi or mobile data, then try again."
        assessment.captivePortal ->
            "A captive portal is active. Complete the network login page first, then start Aether Smart."
        !assessment.internetValidated ->
            "Android has not validated Internet access on this network yet. Wait for the connection to become available, then retry."
        else -> null
    }

    private fun createProfileFromAssessment(
        context: Context,
        assessment: Assessment,
        listenPort: Int,
    ): AetherProfile {
        val compatible = resolveAvailableCarrier(
            assessment = assessment,
            psiphonAvailable = AetherCoreManager.isPsiphonSupported(context),
            torAvailable = AetherCoreManager.isTorSupported(context),
        )
        return profileFor(compatible, listenPort)
    }

    internal fun resolveAvailableCarrier(
        assessment: Assessment,
        psiphonAvailable: Boolean,
        torAvailable: Boolean,
    ): Assessment = when (assessment.recommendedCarrier) {
        CarrierPath.PURE -> assessment
        CarrierPath.PSIPHON -> when {
            psiphonAvailable -> assessment
            torAvailable -> withCarrier(assessment, CarrierPath.TOR, "Aether's internal Psiphon binary is unavailable; using Aether's internal Tor mode.")
            else -> withCarrier(assessment, CarrierPath.PURE, "Internal Psiphon and Tor are unavailable; using standalone Aether.")
        }
        CarrierPath.TOR -> when {
            torAvailable -> assessment
            psiphonAvailable -> withCarrier(assessment, CarrierPath.PSIPHON, "Aether's internal Tor runtime is unavailable; using Aether's internal Psiphon mode.")
            else -> withCarrier(assessment, CarrierPath.PURE, "Internal Tor and Psiphon are unavailable; using standalone Aether.")
        }
        CarrierPath.PSIPHON_TOR -> when {
            psiphonAvailable && torAvailable -> assessment
            psiphonAvailable -> withCarrier(assessment, CarrierPath.PSIPHON, "Both-carrier mode is unavailable; using Aether's internal Psiphon path.")
            torAvailable -> withCarrier(assessment, CarrierPath.TOR, "Both-carrier mode is unavailable; using Aether's internal Tor path.")
            else -> withCarrier(assessment, CarrierPath.PURE, "Internal Psiphon and Tor are unavailable; using standalone Aether.")
        }
    }

    private fun withCarrier(source: Assessment, carrier: CarrierPath, reason: String): Assessment {
        if (carrier == CarrierPath.PURE) {
            return source.copy(
                recommendedProtocol = AetherProtocol.WG,
                recommendedTransport = AetherTransport.HTTP3,
                recommendedScanMode = AetherScanMode.BALANCED,
                recommendedCarrier = CarrierPath.PURE,
                preferIranianSni = false,
                enableFragment = false,
                obfuscation = null,
                reason = reason,
            )
        }
        val veryLow = source.downstreamKbps in 1 until 1_500 || source.upstreamKbps in 1 until 400
        return source.copy(
            recommendedProtocol = AetherProtocol.MASQUE,
            recommendedTransport = AetherTransport.HTTP2,
            recommendedScanMode = if (veryLow) AetherScanMode.FULL else AetherScanMode.BALANCED,
            recommendedCarrier = carrier,
            preferIranianSni = source.access == Access.CELLULAR && source.metered,
            enableFragment = source.enableFragment,
            obfuscation = source.obfuscation ?: "light",
            reason = reason,
        )
    }

    internal fun profileFor(assessment: Assessment, listenPort: Int = 10819): AetherProfile {
        val port = listenPort.takeIf { it in 1024..65532 } ?: 10819
        val carrier = assessment.recommendedCarrier
        val sni = AetherSmartSniPool.preferredSni(
            access = assessment.access,
            metered = assessment.metered,
            preferIranian = assessment.preferIranianSni,
            forceIranian = assessment.access == Access.CELLULAR && assessment.preferIranianSni,
        )

        val tor = if (carrier == CarrierPath.TOR || carrier == CarrierPath.PSIPHON_TOR) AetherTor.INSIDE else AetherTor.OFF
        val psiphon = if (carrier == CarrierPath.PSIPHON || carrier == CarrierPath.PSIPHON_TOR) AetherPsiphon.INSIDE else AetherPsiphon.OFF
        val protocol = if (carrier == CarrierPath.PURE) assessment.recommendedProtocol else AetherProtocol.MASQUE
        val transport = if (carrier != CarrierPath.PURE || assessment.enableFragment) AetherTransport.HTTP2 else assessment.recommendedTransport
        val remark = when (carrier) {
            CarrierPath.PURE -> "Aether Smart"
            CarrierPath.PSIPHON -> "Aether Smart · سایفون داخلی"
            CarrierPath.TOR -> "Aether Smart · تور داخلی"
            CarrierPath.PSIPHON_TOR -> "Aether Smart · سایفون + تور داخلی"
        }

        val restricted = assessment.access == Access.CELLULAR ||
            assessment.metered ||
            assessment.roaming ||
            assessment.enableFragment ||
            (assessment.obfuscation != null && assessment.obfuscation != "light") ||
            carrier != CarrierPath.PURE

        val useFragment = assessment.enableFragment && protocol.overMasque && transport == AetherTransport.HTTP2
        val aggressive = assessment.obfuscation == "aggressive" ||
            (assessment.downstreamKbps in 1 until 1_500) ||
            (assessment.upstreamKbps in 1 until 400)

        val fragSize = when {
            !useFragment -> null
            aggressive -> "8-20"
            else -> "10-30"
        }
        val fragDelay = when {
            !useFragment -> null
            aggressive -> "2-10"
            else -> "5-15"
        }

        val useEch = restricted && protocol.overMasque

        val scan = when {
            carrier == CarrierPath.PSIPHON_TOR || aggressive -> AetherScanMode.IRONCLAD
            restricted -> when (assessment.recommendedScanMode) {
                AetherScanMode.FAST, AetherScanMode.BALANCED -> AetherScanMode.FULL
                else -> assessment.recommendedScanMode
            }
            else -> assessment.recommendedScanMode
        }

        return AetherProfile(
            remark = remark,
            protocol = protocol,
            transport = transport,
            scanMode = scan,
            ipVersion = AetherIpVersion.AUTO,
            endpoint = null,
            innerEndpoint = null,
            masqueSni = sni,
            listenPort = port,
            tor = tor,
            psiphon = psiphon,
            opener = "auto",
            tlsFingerprint = "chrome",
            nat64 = null,
            dns = null,
            torBridges = "auto",
            torBridgeLines = null,
            obfuscation = assessment.obfuscation,
            fragment = useFragment,
            fragmentSize = fragSize,
            fragmentDelay = fragDelay,
            ech = useEch,
            echDns = if (useEch) "udp://1.1.1.1" else null,
            echDomain = if (useEch) sni else null,
            psiphonMode = if (carrier == CarrierPath.PSIPHON || carrier == CarrierPath.PSIPHON_TOR) "auto" else "auto",
            psiphonTactics = if (aggressive) "all" else "auto",
        )
    }

    fun fallbackProfiles(
        context: Context,
        failed: AetherProfile,
        capabilities: NetworkCapabilities? = null,
    ): List<AetherProfile> {
        val base = assess(capabilities ?: UnderlyingNetwork.bestAvailable(context)?.second)
        val psiphonAvailable = AetherCoreManager.isPsiphonSupported(context)
        val torAvailable = AetherCoreManager.isTorSupported(context)
        val resolved = resolveAvailableCarrier(base, psiphonAvailable, torAvailable)
        val candidates = mutableListOf<AetherProfile>()

        fun enqueue(candidate: AetherProfile) {
            if (requiresReconfigure(failed, candidate) && candidates.none { strategyKey(it) == strategyKey(candidate) }) {
                candidates += candidate
            }
        }

        val nextSnis = AetherSmartSniPool.fallbackCandidates(
            access = base.access,
            metered = base.metered || base.roaming,
            preferIranian = base.preferIranianSni,
            currentSni = failed.masqueSni,
        )

        if (failed.protocol.overMasque) {
            nextSnis.take(MAX_SNI_FALLBACKS).forEach { sni ->
                enqueue(failed.copy(masqueSni = sni))
            }
        } else if (carrierOf(failed) == CarrierPath.PURE && failed.protocol == AetherProtocol.WG) {
            val sni = nextSnis.firstOrNull()
            if (sni != null) {
                val veryLow = base.downstreamKbps in 1 until 1_500 || base.upstreamKbps in 1 until 400
                enqueue(
                    failed.copy(
                        remark = "Aether Smart · MASQUE fallback",
                        protocol = AetherProtocol.MASQUE,
                        transport = AetherTransport.HTTP2,
                        scanMode = if (veryLow) AetherScanMode.FULL else AetherScanMode.BALANCED,
                        masqueSni = sni,
                        fragment = false,
                        fragmentSize = null,
                        fragmentDelay = null,
                        obfuscation = "light",
                    ),
                )
            }
        }

        val order = fallbackOrder(carrierOf(failed), resolved.recommendedCarrier)
        for (carrier in order) {
            val available = when (carrier) {
                CarrierPath.PURE -> true
                CarrierPath.PSIPHON -> psiphonAvailable
                CarrierPath.TOR -> torAvailable
                CarrierPath.PSIPHON_TOR -> psiphonAvailable && torAvailable
            }
            if (!available) continue

            val route = profileFor(
                withCarrier(base, carrier, "Aether Smart fallback selected " + carrier.name),
                failed.listenPort,
            )
            enqueue(route)

            if (route.protocol.overMasque) {
                val alternateSni = AetherSmartSniPool.fallbackCandidates(
                    access = base.access,
                    metered = base.metered || base.roaming,
                    preferIranian = base.preferIranianSni,
                    currentSni = route.masqueSni,
                ).firstOrNull()
                if (alternateSni != null) enqueue(route.copy(masqueSni = alternateSni))
            }
            if (candidates.size >= MAX_PROFILE_FALLBACKS) break
        }

        return candidates.take(MAX_PROFILE_FALLBACKS)
    }

    internal fun fallbackOrder(failed: CarrierPath, preferred: CarrierPath): List<CarrierPath> {
        val secondary = when (failed) {
            CarrierPath.PURE -> listOf(CarrierPath.PSIPHON, CarrierPath.TOR, CarrierPath.PSIPHON_TOR)
            CarrierPath.PSIPHON -> listOf(CarrierPath.TOR, CarrierPath.PURE)
            CarrierPath.TOR -> listOf(CarrierPath.PSIPHON, CarrierPath.PURE)
            CarrierPath.PSIPHON_TOR -> listOf(CarrierPath.PSIPHON, CarrierPath.TOR, CarrierPath.PURE)
        }
        val preferredCandidates = when {
            failed == CarrierPath.PSIPHON && preferred == CarrierPath.PSIPHON_TOR -> emptyList()
            failed == CarrierPath.TOR && preferred == CarrierPath.PSIPHON_TOR -> emptyList()
            failed == CarrierPath.PSIPHON_TOR && preferred == CarrierPath.PSIPHON_TOR -> emptyList()
            else -> listOf(preferred)
        }
        return (preferredCandidates + secondary).distinct().filterNot { it == failed }
    }

    /**
     * Recovery order: last verified route first, then newly generated fallbacks.
     * The currently failed route and duplicate strategies are removed.
     */
    fun recoveryCandidates(
        lastVerified: AetherProfile?,
        failed: AetherProfile,
        fallbacks: List<AetherProfile>,
    ): List<AetherProfile> {
        val failedKey = strategyKey(failed)
        return (listOfNotNull(lastVerified?.takeIf { strategyKey(it) != failedKey }) + fallbacks)
            .distinctBy { strategyKey(it) }
            .filterNot { strategyKey(it) == failedKey }
    }

    fun carrierOf(profile: AetherProfile): CarrierPath = when {
        profile.psiphon != AetherPsiphon.OFF && profile.tor != AetherTor.OFF -> CarrierPath.PSIPHON_TOR
        profile.psiphon != AetherPsiphon.OFF -> CarrierPath.PSIPHON
        profile.tor != AetherTor.OFF -> CarrierPath.TOR
        else -> CarrierPath.PURE
    }

    fun strategyKey(profile: AetherProfile): String = listOf(
        profile.protocol.name,
        profile.transport.name,
        profile.scanMode.name,
        profile.masqueSni.orEmpty(),
        profile.tor.name,
        profile.psiphon.name,
        profile.fragment.toString(),
        profile.fragmentSize.orEmpty(),
        profile.fragmentDelay.orEmpty(),
        profile.obfuscation.orEmpty(),
        profile.ech.toString(),
    ).joinToString("|")

    fun requiresReconfigure(current: AetherProfile, next: AetherProfile): Boolean =
        strategyKey(current) != strategyKey(next)

    fun stabilizeForCurrentProfile(
        current: AetherProfile,
        proposed: AetherProfile,
        assessment: Assessment,
    ): AetherProfile {
        val currentCarrier = carrierOf(current)
        val proposedCarrier = carrierOf(proposed)

        // Keep the active route when a network transition is not yet usable.
        if (currentCarrier == proposedCarrier) return current
        if (assessment.captivePortal || !assessment.hasInternet || !assessment.internetValidated) {
            return current
        }

        val meteredCellular = assessment.access == Access.CELLULAR &&
            (assessment.metered || assessment.roaming)
        if (!meteredCellular) return proposed

        return when (currentCarrier) {
            CarrierPath.PSIPHON_TOR -> {
                // Both directions must recover before dropping one of the two carriers.
                val recovered = assessment.downstreamKbps >= DUAL_CARRIER_RECOVERY_DOWNSTREAM_KBPS &&
                    assessment.upstreamKbps >= DUAL_CARRIER_RECOVERY_UPSTREAM_KBPS
                if (recovered) proposed else current
            }
            CarrierPath.PSIPHON -> {
                // A small cellular bandwidth fluctuation must not immediately remove Psiphon.
                val fullyRecovered =
                    assessment.downstreamKbps >= SINGLE_CARRIER_RECOVERY_DOWNSTREAM_KBPS &&
                        assessment.upstreamKbps >= SINGLE_CARRIER_RECOVERY_UPSTREAM_KBPS
                if (proposedCarrier == CarrierPath.PURE && !fullyRecovered) current else proposed
            }
            else -> proposed
        }
    }

    /**
     * Apply conservative, measured-quality hints to the next Aether profile.
     * TCP connect measurements are heuristic and never treated as proof of DPI.
     */
    fun applyMeasuredQuality(
        profile: AetherProfile,
        assessment: Assessment,
        quality: AetherSmartDiagnostics.Snapshot,
    ): AetherProfile {
        val rtt = quality.averageTcpConnectMs ?: return profile
        val probeFailure = quality.tcpProbeFailurePercent ?: return profile
        val jitter = quality.jitterMs ?: 0L
        if (quality.sampleCount < 2) return profile

        val unstable = probeFailure >= 25 || rtt >= 700 || jitter >= 150 ||
            (quality.qualityScore != null && quality.qualityScore < 40)
        val healthy = probeFailure <= 3 && rtt <= 180 && jitter <= 35 &&
            (quality.qualityScore == null || quality.qualityScore >= 85)

        if (unstable && profile.protocol == AetherProtocol.WG) {
            val sni = profile.masqueSni ?: AetherSmartSniPool.preferredSni(
                access = assessment.access,
                metered = assessment.metered,
                preferIranian = assessment.preferIranianSni,
                forceIranian = assessment.access == Access.CELLULAR && assessment.preferIranianSni,
            )
            return profile.copy(
                remark = "Aether Smart · کیفیت شبکه ناپایدار",
                protocol = AetherProtocol.MASQUE,
                transport = AetherTransport.HTTP2,
                scanMode = AetherScanMode.FULL,
                masqueSni = sni,
                obfuscation = profile.obfuscation ?: "medium",
                fragment = false,
                fragmentSize = null,
                fragmentDelay = null,
            )
        }

        // Prefer the lighter HTTP/3 path only when measurements are consistently healthy,
        // and only when no internal carrier or fragmentation requirement pins HTTP/2.
        if (
            healthy &&
            profile.protocol.overMasque &&
            profile.transport == AetherTransport.HTTP2 &&
            !profile.fragment &&
            profile.tor == AetherTor.OFF &&
            profile.psiphon == AetherPsiphon.OFF
        ) {
            return profile.copy(
                remark = "Aether Smart · مسیر کم‌تأخیر",
                transport = AetherTransport.HTTP3,
                scanMode = if (profile.scanMode == AetherScanMode.IRONCLAD) AetherScanMode.BALANCED else profile.scanMode,
            )
        }
        return profile
    }

    fun describe(profile: AetherProfile, assessment: Assessment): String {
        val parts = mutableListOf<String>()
        parts += when (carrierOf(profile)) {
            CarrierPath.PURE -> "اتر خالص"
            CarrierPath.PSIPHON -> "اتر + سایفون داخلی"
            CarrierPath.TOR -> "اتر + تور داخلی"
            CarrierPath.PSIPHON_TOR -> "اتر + سایفون + تور"
        }
        parts += profile.protocol.name
        parts += profile.transport.name
        if (profile.masqueSni != null) parts += "SNI=" + profile.masqueSni
        if (profile.ech) parts += "ECH"
        if (profile.fragment) parts += "fragment"
        if (profile.obfuscation != null) parts += profile.obfuscation
        parts += assessment.reason
        return parts.joinToString(" · ")
    }

    internal fun recommendFull(
        access: Access,
        metered: Boolean,
        downstreamKbps: Int,
        upstreamKbps: Int = 0,
        hasInternet: Boolean = true,
        internetValidated: Boolean = true,
        captivePortal: Boolean = false,
        roaming: Boolean = false,
    ): Assessment {
        val downKnown = downstreamKbps > 0
        val upKnown = upstreamKbps > 0
        val lowDown = downKnown && downstreamKbps < 5_000
        val veryLowDown = downKnown && downstreamKbps < 1_500
        val lowUp = upKnown && upstreamKbps < 1_500
        val veryLowUp = upKnown && upstreamKbps < 400
        val lowBandwidth = lowDown || lowUp
        val veryLowBandwidth = veryLowDown || veryLowUp
        val cellular = access == Access.CELLULAR
        val meteredOrRoaming = metered || roaming
        val preferIranian = cellular && meteredOrRoaming
        val dualCarrierCellular = cellular && meteredOrRoaming &&
            downKnown && upKnown && downstreamKbps < 900 && upstreamKbps < 250

        val protocol: AetherProtocol
        val transport: AetherTransport
        val scan: AetherScanMode
        val carrier: CarrierPath
        val fragment: Boolean
        val noize: String?
        val reason: String

        when {
            !hasInternet || captivePortal || access == Access.OFFLINE -> {
                protocol = AetherProtocol.WG
                transport = AetherTransport.HTTP3
                scan = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE
                fragment = false
                noize = null
                reason = "No usable Internet path is available; use the conservative Aether default until the network is ready."
            }
            dualCarrierCellular -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scan = AetherScanMode.IRONCLAD
                carrier = CarrierPath.PSIPHON_TOR
                fragment = true
                noize = "aggressive"
                reason = "Both Android bandwidth estimates are critically low on a metered/roaming cellular link; start Aether's internal Psiphon and Tor chains together with IRONCLAD scan, ECH and aggressive fragment/noize, then fall back to one carrier if either fails."
            }
            cellular && meteredOrRoaming && (!internetValidated || lowBandwidth) -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scan = AetherScanMode.FULL
                carrier = CarrierPath.PSIPHON
                fragment = true
                noize = "medium"
                reason = "Metered or roaming cellular link looks constrained or unvalidated; prefer Aether internal Psiphon with MASQUE/H2, Iranian SNI priority and stronger anti-DPI."
            }
            cellular && meteredOrRoaming -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP3
                scan = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE
                fragment = false
                noize = "light"
                reason = "Metered/roaming cellular with acceptable or unknown bandwidth; keep the pure Aether MASQUE/HTTP3 path lightweight while prioritizing Iranian SNI."
            }
            meteredOrRoaming && (veryLowBandwidth || (hasInternet && !internetValidated)) -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scan = if (veryLowBandwidth) AetherScanMode.IRONCLAD else AetherScanMode.FULL
                carrier = CarrierPath.TOR
                fragment = true
                noize = if (veryLowBandwidth) "aggressive" else "medium"
                reason = "Non-cellular metered link is very weak or not validated; try Aether internal Tor under MASQUE/H2."
            }
            lowBandwidth || !internetValidated -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scan = if (veryLowBandwidth) AetherScanMode.IRONCLAD else AetherScanMode.FULL
                carrier = CarrierPath.PURE
                fragment = true
                noize = if (veryLowBandwidth) "aggressive" else "medium"
                reason = "Estimated bandwidth is low or Android cannot validate this Internet path; use Aether MASQUE/HTTP2 and scan for a reachable gateway."
            }
            cellular -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP3
                scan = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE
                fragment = false
                noize = "light"
                reason = "Unmetered cellular; keep Aether lightweight while prioritizing Iranian SNI candidates."
            }
            access == Access.WIFI || access == Access.ETHERNET -> {
                protocol = AetherProtocol.WG
                transport = AetherTransport.HTTP3
                scan = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE
                fragment = false
                noize = null
                reason = if (access == Access.WIFI) {
                    "Wi-Fi looks healthy; use standalone Aether with WireGuard/HTTP3."
                } else {
                    "Ethernet looks healthy; use standalone Aether with WireGuard/HTTP3."
                }
            }
            else -> {
                protocol = AetherProtocol.WG
                transport = AetherTransport.HTTP3
                scan = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE
                fragment = false
                noize = null
                reason = "Network type or quality is unknown; use the conservative standalone Aether path."
            }
        }

        return Assessment(
            access = access,
            metered = metered,
            downstreamKbps = downstreamKbps.coerceAtLeast(0),
            upstreamKbps = upstreamKbps.coerceAtLeast(0),
            recommendedProtocol = protocol,
            recommendedTransport = transport,
            recommendedScanMode = scan,
            recommendedCarrier = carrier,
            preferIranianSni = protocol.overMasque && (
                preferIranian || cellular || metered || roaming || lowBandwidth ||
                    (hasInternet && !internetValidated) || noize != null
            ),
            enableFragment = fragment,
            obfuscation = noize,
            reason = reason,
            hasInternet = hasInternet,
            internetValidated = internetValidated,
            captivePortal = captivePortal,
            roaming = roaming,
        )
    }

    internal fun recommend(
        access: Access,
        metered: Boolean,
        downstreamKbps: Int,
    ): Pair<AetherProtocol, AetherTransport> {
        val full = recommendFull(access, metered, downstreamKbps)
        return full.recommendedProtocol to full.recommendedTransport
    }

    private fun offline() = Assessment(
        access = Access.OFFLINE,
        metered = true,
        downstreamKbps = 0,
        upstreamKbps = 0,
        recommendedProtocol = AetherProtocol.WG,
        recommendedTransport = AetherTransport.HTTP3,
        recommendedScanMode = AetherScanMode.BALANCED,
        recommendedCarrier = CarrierPath.PURE,
        preferIranianSni = false,
        enableFragment = false,
        obfuscation = null,
        reason = "No active underlying network is available; Aether Smart will use its safe default and re-evaluate when a network appears.",
        hasInternet = false,
        internetValidated = false,
    )
}
