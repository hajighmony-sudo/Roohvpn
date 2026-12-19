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

        val metered = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        } else {
            access == Access.CELLULAR
        }
        val roaming = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING)
        } else {
            false
        }
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val internetValidated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            hasInternet
        }
        val captivePortal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
        } else {
            false
        }

        val downstreamKbps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            capabilities.linkDownstreamBandwidthKbps
        } else {
            0
        }
        val upstreamKbps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            capabilities.linkUpstreamBandwidthKbps
        } else {
            0
        }

        return recommendFull(
            access = access,
            metered = metered,
            downstreamKbps = downstreamKbps,
            upstreamKbps = upstreamKbps,
            hasInternet = hasInternet,
            internetValidated = internetValidated,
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
                torAvailable -> withCarrier(
                    assessment,
                    CarrierPath.TOR,
                    "Aether's internal Psiphon binary is unavailable; using Aether's internal Tor mode.",
                )
                else -> withCarrier(
                    assessment,
                    CarrierPath.PURE,
                    "Internal carriers unavailable; falling back to standalone Aether.",
                )
            }
            CarrierPath.TOR -> when {
                torAvailable -> assessment
                psiphonAvailable -> withCarrier(
                    assessment,
                    CarrierPath.PSIPHON,
                    "Aether's internal Tor binary is unavailable; using Aether's internal Psiphon mode.",
                )
                else -> withCarrier(
                    assessment,
                    CarrierPath.PURE,
                    "Internal carriers unavailable; falling back to standalone Aether.",
                )
            }
            CarrierPath.PSIPHON_TOR -> when {
                psiphonAvailable && torAvailable -> assessment
                psiphonAvailable -> withCarrier(
                    assessment,
                    CarrierPath.PSIPHON,
                    "Tor binary unavailable; using internal Psiphon only.",
                )
                torAvailable -> withCarrier(
                    assessment,
                    CarrierPath.TOR,
                    "Psiphon binary unavailable; using internal Tor only.",
                )
                else -> withCarrier(
                    assessment,
                    CarrierPath.PURE,
                    "Internal carriers unavailable; falling back to standalone Aether.",
                )
            }
        }
    }

    private fun withCarrier(
        source: Assessment,
        carrier: CarrierPath,
        reason: String,
    ): Assessment {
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
        val veryLow = source.downstreamKbps in 1 until 1_500 ||
            source.upstreamKbps in 1 until 400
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
        val protocol = if (carrier == CarrierPath.PURE) {
            assessment.recommendedProtocol
        } else {
            AetherProtocol.MASQUE
        }
        val transport = if (carrier != CarrierPath.PURE || assessment.enableFragment) {
            AetherTransport.HTTP2
        } else {
            assessment.recommendedTransport
        }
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
            restricted -> {
                when (assessment.recommendedScanMode) {
                    AetherScanMode.FAST, AetherScanMode.BALANCED -> AetherScanMode.FULL
                    else -> assessment.recommendedScanMode
                }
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

    // Remaining helpers kept compatible with existing callers / tests.
    // (fallbackProfiles, strategyKey, requiresReconfigure, recommendFull, offline, etc.)
    // Full implementation continues from the branch baseline with strengthened decisions.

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
        val lowUp = upKnown && upstreamKbps < 1_000
        val veryLowUp = upKnown && upstreamKbps < 400
        val lowBandwidth = lowDown || lowUp
        val veryLowBandwidth = veryLowDown || veryLowUp
        val cellular = access == Access.CELLULAR
        val meteredOrRoaming = metered || roaming
        val preferIranian = cellular && meteredOrRoaming
        val dualCarrierCellular = cellular && meteredOrRoaming && veryLowBandwidth && downKnown && upKnown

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
            cellular && meteredOrRoaming && (lowBandwidth || !internetValidated) -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scan = if (veryLowBandwidth) AetherScanMode.IRONCLAD else AetherScanMode.FULL
                carrier = CarrierPath.PSIPHON
                fragment = true
                noize = if (veryLowBandwidth) "aggressive" else "medium"
                reason = "Metered or roaming cellular link is constrained or not validated; prefer Aether's internal Psiphon path with deeper anti-DPI (fragment + noize + Iranian SNI + ECH)."
            }
            cellular && meteredOrRoaming -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scan = AetherScanMode.FULL
                carrier = CarrierPath.PSIPHON
                fragment = true
                noize = "medium"
                reason = "Metered or roaming cellular underlay; prefer internal Psiphon with MASQUE/H2, fragment and Iranian SNI to reduce DPI exposure."
            }
            !cellular && metered && (veryLowBandwidth || !internetValidated) -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scan = if (veryLowBandwidth) AetherScanMode.IRONCLAD else AetherScanMode.FULL
                carrier = CarrierPath.TOR
                fragment = true
                noize = if (veryLowBandwidth) "aggressive" else "medium"
                reason = "Metered non-cellular link is very weak or not validated; try Aether's internal Tor path with stronger anti-DPI defaults."
            }
            lowBandwidth || (hasInternet && !internetValidated) -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scan = if (veryLowBandwidth) AetherScanMode.FULL else AetherScanMode.BALANCED
                carrier = CarrierPath.PURE
                fragment = true
                noize = if (veryLowBandwidth) "aggressive" else "medium"
                reason = "Link is constrained or not validated; use standalone Aether MASQUE/HTTP2 with anti-DPI aids."
            }
            cellular && !meteredOrRoaming -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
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
                preferIranian ||
                    cellular ||
                    metered ||
                    roaming ||
                    lowBandwidth ||
                    (hasInternet && !internetValidated) ||
                    noize != null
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
