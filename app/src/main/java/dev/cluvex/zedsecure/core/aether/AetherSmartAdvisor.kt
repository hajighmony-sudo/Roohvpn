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

    /**
     * Evaluate the best physical Internet underlay. Do not trust activeNetwork here: once any
     * VPN is active Android may report that VPN as the default network rather than its underlay.
     */
    fun assess(context: Context): Assessment {
        val physical = UnderlyingNetwork.bestAvailable(context) ?: return offline()
        return assess(physical.second)
    }

    /** Evaluate a specific physical underlay reported by UnderlyingNetwork. */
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
            "This network requires sign-in. Complete the Wi-Fi network sign-in first, then start Aether Smart."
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
    ): Assessment {
        return when (assessment.recommendedCarrier) {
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
        val restricted = assessment.access == Access.CELLULAR || assessment.metered || assessment.roaming ||
            assessment.enableFragment || (assessment.obfuscation != null && assessment.obfuscation != "light") ||
            carrier != CarrierPath.PURE
        val useFragment = assessment.enableFragment && protocol.overMasque && transport == AetherTransport.HTTP2
        val aggressive = assessment.obfuscation == "aggressive" ||
            (assessment.downstreamKbps in 1 until 1_500) || (assessment.upstreamKbps in 1 until 400)
        val fragSize = when { !useFragment -> null; aggressive -> "8-20"; else -> "10-30" }
        val fragDelay = when { !useFragment -> null; aggressive -> "2-10"; else -> "5-15" }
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
            tor = tor,
            psiphon = psiphon,
            scanMode = scan,
            ipVersion = AetherIpVersion.AUTO,
            endpoint = null,
            listenPort = port,
            exitCountry = null,
            handshakeVia = null,
            obfuscation = assessment.obfuscation,
            fragment = useFragment,
            fragmentSize = fragSize,
            fragmentDelay = fragDelay,
            ech = useEch,
            echDns = if (useEch) "cloudflare" else null,
            echDomain = if (useEch) sni else null,
            innerEndpoint = null,
            masqueSni = sni,
            opener = "auto",
            tlsFingerprint = "chrome",
            nat64 = null,
            dns = null,
            torBridges = "auto",
            torBridgeLines = null,
            torRelays = "auto",
            psiphonMode = "auto",
            psiphonTactics = if (aggressive) "all" else "auto",
            psiphonCdnIps = null,
            psiphonCdnSni = if (restricted && sni != null) sni else null,
            psiphonCdnSets = null,
            psiphonRegion = null,
        )
    }

    fun fallbackProfiles(
        context: Context,
        failed: AetherProfile,
        capabilities: NetworkCapabilities?,
    ): List<AetherProfile> {
        val base = assess(capabilities)
        if (startBlockReason(base) != null) return emptyList()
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
            nextSnis.take(MAX_SNI_FALLBACKS).forEach { sni -> enqueue(failed.copy(masqueSni = sni)) }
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
            val route = profileFor(withCarrier(base, carrier, "Aether Smart fallback selected " + carrier.name), failed.listenPort)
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

    fun carrierOf(profile: AetherProfile): CarrierPath = when {
        profile.psiphon != AetherPsiphon.OFF && profile.tor != AetherTor.OFF -> CarrierPath.PSIPHON_TOR
        profile.psiphon != AetherPsiphon.OFF -> CarrierPath.PSIPHON
        profile.tor != AetherTor.OFF -> CarrierPath.TOR
        else -> CarrierPath.PURE
    }

    fun strategyKey(profile: AetherProfile): String = listOf(
        profile.protocol.value, profile.transport.value, profile.tor.value, profile.psiphon.value,
        profile.masqueSni.orEmpty().lowercase(), profile.scanMode.value,
        profile.fragment.toString(), profile.fragmentSize.orEmpty(), profile.fragmentDelay.orEmpty(),
        profile.obfuscation.orEmpty(),
    ).joinToString("|")

    fun requiresReconfigure(current: AetherProfile, next: AetherProfile): Boolean =
        current.protocol != next.protocol || current.transport != next.transport ||
            current.tor != next.tor || current.psiphon != next.psiphon ||
            current.scanMode != next.scanMode || current.masqueSni != next.masqueSni ||
            current.fragment != next.fragment || current.fragmentSize != next.fragmentSize ||
            current.fragmentDelay != next.fragmentDelay || current.obfuscation != next.obfuscation

    fun stabilizeForCurrentProfile(current: AetherProfile, proposed: AetherProfile, assessment: Assessment): AetherProfile {
        val currentCarrier = carrierOf(current)
        val proposedCarrier = carrierOf(proposed)
        if (currentCarrier == CarrierPath.PSIPHON_TOR) {
            if (proposedCarrier == CarrierPath.PSIPHON_TOR) return proposed
            val leftMeteredCellular = assessment.access != Access.CELLULAR || (!assessment.metered && !assessment.roaming)
            val criticalLinkRecovered = assessment.hasInternet && assessment.internetValidated && !assessment.captivePortal &&
                assessment.downstreamKbps >= 1_500 && assessment.upstreamKbps >= 400
            return if (leftMeteredCellular || criticalLinkRecovered) proposed else current
        }
        if (currentCarrier == CarrierPath.PURE || proposedCarrier != CarrierPath.PURE) return proposed
        val networkRecovered = assessment.hasInternet && assessment.internetValidated && !assessment.captivePortal &&
            assessment.downstreamKbps >= 8_000 && assessment.upstreamKbps >= 2_500
        return if (networkRecovered) proposed else current
    }

    fun describe(profile: AetherProfile, assessment: Assessment): String {
        val network = when (assessment.access) {
            Access.WIFI -> "Wi-Fi"; Access.CELLULAR -> "Cellular"; Access.ETHERNET -> "Ethernet"
            Access.OTHER -> "Other network"; Access.OFFLINE -> "Offline"
        }
        val path = when (carrierOf(profile)) {
            CarrierPath.PURE -> "Aether"
            CarrierPath.PSIPHON -> "Aether + internal Psiphon"
            CarrierPath.TOR -> "Aether + internal Tor"
            CarrierPath.PSIPHON_TOR -> "Aether + internal Psiphon and internal Tor (concurrent exits)"
        }
        val details = mutableListOf(network, if (assessment.metered) "metered" else "unmetered")
        if (assessment.roaming) details += "roaming"
        details += if (assessment.internetValidated) "Internet validated" else "Internet not validated"
        details += path
        details += profile.protocol.value + "/" + profile.transport.value
        details += "scan=" + profile.scanMode.value
        profile.masqueSni?.takeIf { it.isNotBlank() }?.let { details += "SNI=" + it }
        if (profile.fragment) details += "fragment"
        profile.obfuscation?.takeIf { it.isNotBlank() }?.let { details += "obfuscation=" + it }
        details += assessment.reason
        return details.joinToString(" · ")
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
        val dualCarrierCellular = cellular && meteredOrRoaming && downKnown && upKnown && downstreamKbps < 900 && upstreamKbps < 250

        val protocol: AetherProtocol
        val transport: AetherTransport
        val scan: AetherScanMode
        val carrier: CarrierPath
        val fragment: Boolean
        val noize: String?
        val reason: String

        when {
            !hasInternet || captivePortal || access == Access.OFFLINE -> {
                protocol = AetherProtocol.WG; transport = AetherTransport.HTTP3; scan = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE; fragment = false; noize = null
                reason = "No usable Internet path is available; use the conservative Aether default until the network is ready."
            }
            dualCarrierCellular -> {
                protocol = AetherProtocol.MASQUE; transport = AetherTransport.HTTP2; scan = AetherScanMode.IRONCLAD
                carrier = CarrierPath.PSIPHON_TOR; fragment = true; noize = "aggressive"
                reason = "Both Android bandwidth estimates are critically low on a metered/roaming cellular link; start Aether's internal Psiphon and Tor chains together with IRONCLAD scan, ECH and aggressive fragment/noize."
            }
            cellular && meteredOrRoaming && (lowBandwidth || !internetValidated) -> {
                protocol = AetherProtocol.MASQUE; transport = AetherTransport.HTTP2
                scan = if (veryLowBandwidth) AetherScanMode.IRONCLAD else AetherScanMode.FULL
                carrier = CarrierPath.PSIPHON; fragment = true; noize = if (veryLowBandwidth) "aggressive" else "medium"
                reason = "Metered or roaming cellular link is constrained or not validated; prefer Aether's internal Psiphon path with deeper anti-DPI."
            }
            cellular && meteredOrRoaming -> {
                protocol = AetherProtocol.MASQUE; transport = AetherTransport.HTTP2; scan = AetherScanMode.FULL
                carrier = CarrierPath.PURE; fragment = true; noize = "medium"
                reason = "Metered or roaming cellular underlay with usable bandwidth; use pure Aether MASQUE/H2, fragment and Iranian SNI."
            }
            !cellular && metered && (veryLowBandwidth || !internetValidated) -> {
                protocol = AetherProtocol.MASQUE; transport = AetherTransport.HTTP2
                scan = if (veryLowBandwidth) AetherScanMode.IRONCLAD else AetherScanMode.FULL
                carrier = CarrierPath.TOR; fragment = true; noize = if (veryLowBandwidth) "aggressive" else "medium"
                reason = "Metered non-cellular link is very weak or not validated; try Aether's internal Tor path."
            }
            lowBandwidth || (hasInternet && !internetValidated) -> {
                protocol = AetherProtocol.MASQUE; transport = AetherTransport.HTTP2
                scan = if (veryLowBandwidth) AetherScanMode.FULL else AetherScanMode.BALANCED
                carrier = CarrierPath.PURE; fragment = true; noize = if (veryLowBandwidth) "aggressive" else "medium"
                reason = "Estimated bandwidth is low or Android cannot validate this Internet path; use Aether MASQUE/HTTP2."
            }
            cellular -> {
                protocol = AetherProtocol.MASQUE; transport = AetherTransport.HTTP3; scan = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE; fragment = false; noize = "light"
                reason = "Unmetered cellular; keep Aether lightweight while prioritizing Iranian SNI candidates."
            }
            access == Access.WIFI || access == Access.ETHERNET -> {
                protocol = AetherProtocol.WG; transport = AetherTransport.HTTP3; scan = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE; fragment = false; noize = null
                reason = if (access == Access.WIFI) "Wi-Fi looks healthy; use standalone Aether with WireGuard/HTTP3."
                else "Ethernet looks healthy; use standalone Aether with WireGuard/HTTP3."
            }
            else -> {
                protocol = AetherProtocol.WG; transport = AetherTransport.HTTP3; scan = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE; fragment = false; noize = null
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
            preferIranianSni = protocol.overMasque && (preferIranian || cellular || metered || roaming || lowBandwidth || (hasInternet && !internetValidated) || noize != null),
            enableFragment = fragment,
            obfuscation = noize,
            reason = reason,
            hasInternet = hasInternet,
            internetValidated = internetValidated,
            captivePortal = captivePortal,
            roaming = roaming,
        )
    }

    internal fun recommend(access: Access, metered: Boolean, downstreamKbps: Int): Pair<AetherProtocol, AetherTransport> {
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
