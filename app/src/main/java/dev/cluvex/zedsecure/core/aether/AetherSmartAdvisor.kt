package dev.cluvex.zedsecure.core.aether

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Privacy-preserving, no-config Aether Smart advisor.
 *
 * Reads only coarse Android network capabilities (transport, metered, reported
 * bandwidth). Never reads phone number, IMSI, ICCID, SIM serial, contacts,
 * location or carrier account data.
 *
 * Builds a ready-to-run [AetherProfile] that:
 * - Chooses pure Aether, Aether+Psiphon or Aether+Tor
 * - Prefers Iranian SNIs when the network looks restricted
 * - Auto-fills protocol, transport, scan mode, fragment, noize and related fields
 * - Leaves endpoint null so the native scanner discovers a working peer
 */
object AetherSmartAdvisor {

    enum class Access { WIFI, CELLULAR, ETHERNET, OTHER, OFFLINE }

    /** High-level path the smart profile should start with. */
    enum class CarrierPath {
        /** Standalone Aether / WARP tunnel. */
        PURE,
        /** Aether with Psiphon as in-tunnel (or reverse) carrier. */
        PSIPHON,
        /** Aether with Tor as in-tunnel (or reverse) carrier. */
        TOR,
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
    )

    /**
     * Create a complete no-manual-config Aether Smart profile.
     * Endpoint stays null; the native scanner must validate a reachable gateway.
     */
    fun createProfile(context: Context, listenPort: Int = 10819): AetherProfile {
        val assessment = assess(context)
        val compatible = resolveAvailableCarrier(
            assessment = assessment,
            psiphonAvailable = AetherCoreManager.isPsiphonSupported(context),
            torAvailable = AetherCoreManager.isTorTransportSupported(context),
        )
        return profileFor(compatible, listenPort)
    }

    /**
     * Resolve the requested carrier against the binaries actually packaged in this build.
     * Psiphon is preferred for restricted/slow mobile links; Tor is a real fallback, not a
     * second process that is started alongside Psiphon. Pure Aether is the final safe option.
     */
    internal fun resolveAvailableCarrier(
        assessment: Assessment,
        psiphonAvailable: Boolean,
        torAvailable: Boolean,
    ): Assessment {
        if (assessment.recommendedCarrier != CarrierPath.PSIPHON || psiphonAvailable) return assessment
        return when {
            torAvailable -> assessment.copy(
                recommendedProtocol = AetherProtocol.MASQUE,
                recommendedTransport = AetherTransport.HTTP2,
                recommendedCarrier = CarrierPath.TOR,
                reason = "Psiphon is unavailable on this build; Aether Smart selected the bundled Tor transport.",
            )
            else -> assessment.copy(
                recommendedProtocol = AetherProtocol.WG,
                recommendedTransport = AetherTransport.HTTP3,
                recommendedScanMode = AetherScanMode.BALANCED,
                recommendedCarrier = CarrierPath.PURE,
                preferIranianSni = false,
                enableFragment = false,
                obfuscation = null,
                reason = "Psiphon and Tor transports are unavailable; Aether Smart selected the standalone WireGuard path.",
            )
        }
    }

    internal fun profileFor(assessment: Assessment, listenPort: Int = 10819): AetherProfile {
        val port = listenPort.takeIf { it in 1024..65532 } ?: 10819
        val sni = AetherSmartSniPool.preferredSni(
            access = assessment.access,
            metered = assessment.metered,
            preferIranian = assessment.preferIranianSni,
            forceIranian = assessment.access == Access.CELLULAR && assessment.preferIranianSni,
        )

        val (tor, psiphon) = when (assessment.recommendedCarrier) {
            CarrierPath.PURE -> AetherTor.OFF to AetherPsiphon.OFF
            CarrierPath.PSIPHON -> AetherTor.OFF to AetherPsiphon.INSIDE
            CarrierPath.TOR -> AetherTor.INSIDE to AetherPsiphon.OFF
        }

        val protocol = when {
            // Reverse / in-tunnel carriers work best with MASQUE family.
            assessment.recommendedCarrier != CarrierPath.PURE &&
                !assessment.recommendedProtocol.overMasque -> AetherProtocol.MASQUE
            else -> assessment.recommendedProtocol
        }

        val transport = when {
            // Prefer H2 when we may need fragment / reverse carriers.
            assessment.enableFragment ||
                assessment.recommendedCarrier != CarrierPath.PURE -> AetherTransport.HTTP2
            else -> assessment.recommendedTransport
        }

        val remark = when (assessment.recommendedCarrier) {
            CarrierPath.PURE -> "Aether Smart"
            CarrierPath.PSIPHON -> "Aether Smart · سایفون"
            CarrierPath.TOR -> "Aether Smart · تور"
        }

        return AetherProfile(
            remark = remark,
            protocol = protocol,
            transport = transport,
            scanMode = assessment.recommendedScanMode,
            ipVersion = AetherIpVersion.AUTO,
            endpoint = null,
            innerEndpoint = null,
            masqueSni = sni,
            listenPort = port,
            tor = tor,
            psiphon = psiphon,
            fragment = assessment.enableFragment && transport == AetherTransport.HTTP2,
            fragmentSize = if (assessment.enableFragment) "10-30" else null,
            fragmentDelay = if (assessment.enableFragment) "5-15" else null,
            obfuscation = assessment.obfuscation,
            opener = "auto",
            tlsFingerprint = "chrome",
            torBridges = "auto",
            torRelays = "auto",
            psiphonMode = "auto",
            psiphonTactics = "auto",
        )
    }

    fun assess(context: Context): Assessment {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return offline()
        val caps = manager.getNetworkCapabilities(network) ?: return offline()

        val access = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Access.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Access.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Access.ETHERNET
            else -> Access.OTHER
        }
        val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        val down = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
        val up = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0)

        return recommendFull(access, metered, down, up)
    }

    /**
     * Full recommendation engine used by both runtime and unit tests.
     *
     * Decision ladder (high → low restriction):
     * 1. Heavy restriction look (cellular + metered + low bandwidth) → MASQUE + Psiphon + Iranian SNI + fragment
     * 2. Medium restriction (cellular or metered) → MASQUE + optional Psiphon + Iranian SNI
     * 3. Clean / high bandwidth Wi-Fi or Ethernet → WG pure, scanner-led, no forced SNI
     * 4. Unknown / offline → conservative WireGuard safe default
     */
    internal fun recommendFull(
        access: Access,
        metered: Boolean,
        downstreamKbps: Int,
        upstreamKbps: Int = 0,
    ): Assessment {
        // Android exposes estimated link bandwidth, not a guaranteed speed test.
        // Use both directions; zero means "unknown", not "slow".
        val lowDownstream = downstreamKbps in 1 until 5_000
        val veryLowDownstream = downstreamKbps in 1 until 1_500
        val lowUpstream = upstreamKbps in 1 until 1_500
        val veryLowUpstream = upstreamKbps in 1 until 400
        val lowBandwidth = lowDownstream || lowUpstream
        val veryLowBandwidth = veryLowDownstream || veryLowUpstream
        val cellular = access == Access.CELLULAR
        val restrictedLooking = cellular && metered
        val heavilyRestricted = cellular && metered && veryLowBandwidth

        val protocol: AetherProtocol
        val transport: AetherTransport
        val scanMode: AetherScanMode
        val carrier: CarrierPath
        val preferIranian: Boolean
        val fragment: Boolean
        val noize: String?
        val reason: String

        when {
            heavilyRestricted -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scanMode = AetherScanMode.FULL
                carrier = CarrierPath.PSIPHON
                preferIranian = true
                fragment = true
                noize = "aggressive"
                reason = "شبکه موبایل محدود و پهنای‌باند پایین؛ اتر + سایفون با SNI ایرانی و fragment پیشنهاد می‌شود."
            }
            restrictedLooking -> {
                protocol = AetherProtocol.MASQUE
                transport = if (lowBandwidth) AetherTransport.HTTP2 else AetherTransport.HTTP3
                scanMode = if (veryLowBandwidth) AetherScanMode.FULL else AetherScanMode.BALANCED
                // Keep fast mobile data on the light pure path; add Psiphon only when
                // the estimated link is constrained in either direction.
                carrier = if (lowBandwidth) CarrierPath.PSIPHON else CarrierPath.PURE
                preferIranian = true
                fragment = lowBandwidth
                noize = when {
                    veryLowBandwidth -> "aggressive"
                    lowBandwidth -> "medium"
                    else -> "light"
                }
                reason = if (carrier == CarrierPath.PSIPHON) {
                    "شبکه موبایل مصرفی با پهنای‌باند محدود؛ اتر + سایفون پیشنهاد می‌شود."
                } else {
                    "شبکه موبایل مصرفی با پهنای‌باند مناسب؛ مسیر سبک Aether انتخاب شد."
                }
            }
            lowBandwidth -> {
                protocol = AetherProtocol.MASQUE
                transport = AetherTransport.HTTP2
                scanMode = if (veryLowBandwidth) AetherScanMode.FULL else AetherScanMode.BALANCED
                carrier = CarrierPath.PURE
                preferIranian = false
                fragment = true
                noize = if (veryLowBandwidth) "aggressive" else "medium"
                reason = "پهنای‌باند تخمینی پایین است؛ مسیر MASQUE با اسکن دقیق‌تر انتخاب شد."
            }
            access == Access.WIFI || access == Access.ETHERNET -> {
                protocol = AetherProtocol.WG
                transport = AetherTransport.HTTP3
                scanMode = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE
                preferIranian = false
                fragment = false
                noize = null
                reason = if (access == Access.WIFI) {
                    "شبکه Wi‑Fi فعال است؛ اتر خالص (WireGuard) با اسکن خودکار پیشنهاد می‌شود."
                } else {
                    "شبکه Ethernet فعال است؛ اتر خالص (WireGuard) پیشنهاد می‌شود."
                }
            }
            access == Access.OFFLINE -> {
                return offline()
            }
            else -> {
                protocol = AetherProtocol.WG
                transport = AetherTransport.HTTP3
                scanMode = AetherScanMode.BALANCED
                carrier = CarrierPath.PURE
                preferIranian = false
                fragment = false
                noize = null
                reason = "نوع شبکه مشخص نیست؛ تنظیم پیش‌فرض WireGuard انتخاب شد."
            }
        }

        return Assessment(
            access = access,
            metered = metered,
            downstreamKbps = downstreamKbps,
            upstreamKbps = upstreamKbps,
            recommendedProtocol = protocol,
            recommendedTransport = transport,
            recommendedScanMode = scanMode,
            recommendedCarrier = carrier,
            preferIranianSni = preferIranian,
            enableFragment = fragment,
            obfuscation = noize,
            reason = reason,
        )
    }

    /** Backward-compatible thin wrapper used by older tests. */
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
        reason = "شبکه فعالی در دسترس نیست؛ پس از اتصال شبکه دوباره ارزیابی کنید.",
    )
}
