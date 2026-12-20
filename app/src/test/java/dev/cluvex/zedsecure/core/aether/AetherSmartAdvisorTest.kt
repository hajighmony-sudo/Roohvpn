package dev.cluvex.zedsecure.core.aether

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AetherSmartAdvisorTest {

    @Test
    fun meteredCellularPrefersMasque() {
        val result = AetherSmartAdvisor.recommend(
            AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 20_000,
        )
        assertEquals(AetherProtocol.MASQUE, result.first)
        assertEquals(AetherTransport.HTTP3, result.second)
    }

    @Test
    fun slowCellularPrefersMasque() {
        val result = AetherSmartAdvisor.recommend(
            AetherSmartAdvisor.Access.CELLULAR,
            metered = false,
            downstreamKbps = 1_500,
        )
        assertEquals(AetherProtocol.MASQUE, result.first)
    }

    @Test
    fun wifiAndEthernetKeepWireGuardAsInitialChoice() {
        for (access in listOf(
            AetherSmartAdvisor.Access.WIFI,
            AetherSmartAdvisor.Access.ETHERNET,
        )) {
            val result = AetherSmartAdvisor.recommend(access, metered = false, downstreamKbps = 50_000)
            assertEquals(AetherProtocol.WG, result.first)
        }
    }

    @Test
    fun fastMeteredCellularKeepsTheLightPureCarrier() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 20_000,
            upstreamKbps = 8_000,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PURE, assessment.recommendedCarrier)
        assertEquals(AetherProtocol.MASQUE, assessment.recommendedProtocol)
        assertFalse(assessment.preferIranianSni)
        val profile = AetherSmartAdvisor.profileFor(assessment)
        assertEquals(AetherPsiphon.OFF, profile.psiphon)
        assertEquals(AetherTor.OFF, profile.tor)
        assertNull(profile.masqueSni)
        assertFalse(assessment.enableFragment)
    }

    @Test
    fun weakUpstreamOnMeteredCellularSelectsPsiphon() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 12_000,
            upstreamKbps = 700,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON, assessment.recommendedCarrier)
        assertTrue(assessment.enableFragment)
    }

    @Test
    fun missingPsiphonFallsBackToTorThenPureAether() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 800,
            upstreamKbps = 200,
        )
        val tor = AetherSmartAdvisor.resolveAvailableCarrier(
            assessment,
            psiphonAvailable = false,
            torAvailable = true,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.TOR, tor.recommendedCarrier)
        assertEquals(AetherTor.INSIDE, AetherSmartAdvisor.profileFor(tor).tor)
        assertEquals(AetherPsiphon.OFF, AetherSmartAdvisor.profileFor(tor).psiphon)

        val pure = AetherSmartAdvisor.resolveAvailableCarrier(
            assessment,
            psiphonAvailable = false,
            torAvailable = false,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PURE, pure.recommendedCarrier)
        assertEquals(AetherProtocol.WG, pure.recommendedProtocol)
    }

    @Test
    fun unknownAndOfflineNetworksUseSafeDefault() {
        for (access in listOf(
            AetherSmartAdvisor.Access.OTHER,
            AetherSmartAdvisor.Access.OFFLINE,
        )) {
            val result = AetherSmartAdvisor.recommend(access, metered = true, downstreamKbps = 0)
            assertEquals(AetherProtocol.WG, result.first)
        }
    }

    @Test
    fun heavilyRestrictedCellularChoosesPsiphonWithoutInferringSniRegion() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 800,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON, assessment.recommendedCarrier)
        assertFalse(assessment.preferIranianSni)
        assertTrue(assessment.enableFragment)
        assertEquals(AetherProtocol.MASQUE, assessment.recommendedProtocol)
        assertEquals(AetherScanMode.FULL, assessment.recommendedScanMode)

        val profile = AetherSmartAdvisor.profileFor(assessment, listenPort = 12000)
        assertEquals(AetherPsiphon.INSIDE, profile.psiphon)
        assertEquals(AetherTor.OFF, profile.tor)
        assertNull(profile.masqueSni)
        assertTrue(profile.fragment)
        assertTrue(profile.remark.contains("سایفون"))
        assertEquals(null, profile.endpoint)
        assertEquals(12000, profile.listenPort)
    }

    @Test
    fun cleanWifiStaysPureWithoutForcedSni() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 80_000,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PURE, assessment.recommendedCarrier)
        assertFalse(assessment.preferIranianSni)
        assertFalse(assessment.enableFragment)

        val profile = AetherSmartAdvisor.profileFor(assessment)
        assertEquals(AetherProtocol.WG, profile.protocol)
        assertEquals(AetherPsiphon.OFF, profile.psiphon)
        assertEquals(AetherTor.OFF, profile.tor)
        assertNull(profile.masqueSni)
        assertEquals("Aether Smart", profile.remark)
        assertEquals(null, profile.endpoint)
    }

    @Test
    fun smartProfileLeavesEndpointForValidatedNativeScan() {
        val assessment = AetherSmartAdvisor.Assessment(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 8_000,
            upstreamKbps = 1_000,
            recommendedProtocol = AetherProtocol.MASQUE,
            recommendedTransport = AetherTransport.HTTP3,
            recommendedScanMode = AetherScanMode.BALANCED,
            recommendedCarrier = AetherSmartAdvisor.CarrierPath.PSIPHON,
            preferIranianSni = true,
            enableFragment = false,
            obfuscation = "light",
            reason = "metered cellular",
        )
        val profile = AetherSmartAdvisor.profileFor(assessment, listenPort = 12000)
        assertTrue(profile.remark.startsWith("Aether Smart"))
        assertEquals(AetherProtocol.MASQUE, profile.protocol)
        assertEquals(AetherIpVersion.AUTO, profile.ipVersion)
        assertEquals(12000, profile.listenPort)
        assertEquals(null, profile.endpoint)
        assertEquals(AetherTor.OFF, profile.tor)
        assertEquals(AetherPsiphon.INSIDE, profile.psiphon)
        assertNotNull(profile.masqueSni)
        assertTrue(AetherSmartSniPool.IRANIAN_PRIMARY.contains(profile.masqueSni.orEmpty()))
    }

    @Test
    fun smartProfileClampsInvalidLocalPort() {
        val assessment = AetherSmartAdvisor.Assessment(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 50_000,
            upstreamKbps = 10_000,
            recommendedProtocol = AetherProtocol.WG,
            recommendedTransport = AetherTransport.HTTP3,
            recommendedScanMode = AetherScanMode.BALANCED,
            recommendedCarrier = AetherSmartAdvisor.CarrierPath.PURE,
            preferIranianSni = false,
            enableFragment = false,
            obfuscation = null,
            reason = "wifi",
        )
        assertEquals(10819, AetherSmartAdvisor.profileFor(assessment, 80).listenPort)
    }

    @Test
    fun sniPoolPrefersIranianOnCellular() {
        val sni = AetherSmartSniPool.preferredSni(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            preferIranian = true,
        )
        assertNotNull(sni)
        assertTrue(AetherSmartSniPool.IRANIAN_PRIMARY.contains(sni))
    }


    @Test
    fun slowMeteredWifiCanSelectAetherInternalTor() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = true,
            downstreamKbps = 900,
            upstreamKbps = 250,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.TOR, assessment.recommendedCarrier)
        val profile = AetherSmartAdvisor.profileFor(assessment)
        assertEquals(AetherTor.INSIDE, profile.tor)
        assertEquals(AetherPsiphon.OFF, profile.psiphon)
        assertEquals(AetherProtocol.MASQUE, profile.protocol)
        assertEquals(AetherTransport.HTTP2, profile.transport)
    }

    @Test
    fun torUnavailableFallsBackToInternalPsiphonWhenPresent() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = true,
            downstreamKbps = 800,
            upstreamKbps = 300,
        )
        val resolved = AetherSmartAdvisor.resolveAvailableCarrier(
            assessment,
            psiphonAvailable = true,
            torAvailable = false,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON, resolved.recommendedCarrier)
    }

    @Test
    fun captivePortalDoesNotPretendTorCanReplaceNetworkSignIn() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = true,
            downstreamKbps = 700,
            upstreamKbps = 200,
            hasInternet = true,
            internetValidated = false,
            captivePortal = true,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PURE, assessment.recommendedCarrier)
        assertEquals(AetherProtocol.WG, assessment.recommendedProtocol)
    }

    @Test
    fun fallbackOrderHonorsCurrentNetworkRecommendationFirst() {
        assertEquals(
            listOf(
                AetherSmartAdvisor.CarrierPath.TOR,
                AetherSmartAdvisor.CarrierPath.PSIPHON,
                AetherSmartAdvisor.CarrierPath.PSIPHON_TOR,
            ),
            AetherSmartAdvisor.fallbackOrder(
                AetherSmartAdvisor.CarrierPath.PURE,
                AetherSmartAdvisor.CarrierPath.TOR,
            ),
        )
        assertEquals(
            listOf(
                AetherSmartAdvisor.CarrierPath.PURE,
                AetherSmartAdvisor.CarrierPath.TOR,
            ),
            AetherSmartAdvisor.fallbackOrder(
                AetherSmartAdvisor.CarrierPath.PSIPHON,
                AetherSmartAdvisor.CarrierPath.PURE,
            ),
        )
    }

    @Test
    fun strategyComparisonIgnoresOnlyNonStrategyBandwidthChanges() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 50_000,
            upstreamKbps = 10_000,
        )
        val profile = AetherSmartAdvisor.profileFor(assessment)
        assertFalse(AetherSmartAdvisor.requiresReconfigure(profile, profile.copy(remark = "same strategy")))
        assertTrue(AetherSmartAdvisor.requiresReconfigure(profile, profile.copy(protocol = AetherProtocol.MASQUE)))
    }


    @Test
    fun currentInternalCarrierIsKeptUntilTheNetworkClearlyRecovers() {
        val constrained = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 800,
            upstreamKbps = 250,
        )
        val current = AetherSmartAdvisor.profileFor(constrained)
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON, AetherSmartAdvisor.carrierOf(current))

        val borderlineRecovery = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 6_000,
            upstreamKbps = 1_800,
        )
        val proposed = AetherSmartAdvisor.profileFor(borderlineRecovery)
        assertEquals(AetherSmartAdvisor.CarrierPath.PURE, AetherSmartAdvisor.carrierOf(proposed))

        val stable = AetherSmartAdvisor.stabilizeForCurrentProfile(
            current = current,
            proposed = proposed,
            assessment = borderlineRecovery,
        )
        assertEquals(current, stable)
    }

    @Test
    fun currentInternalCarrierCanBeReleasedAfterAValidatedHealthyRecovery() {
        val constrained = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 800,
            upstreamKbps = 250,
        )
        val current = AetherSmartAdvisor.profileFor(constrained)
        val recovered = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 80_000,
            upstreamKbps = 20_000,
            hasInternet = true,
            internetValidated = true,
        )
        val proposed = AetherSmartAdvisor.profileFor(recovered)
        val stable = AetherSmartAdvisor.stabilizeForCurrentProfile(
            current = current,
            proposed = proposed,
            assessment = recovered,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PURE, AetherSmartAdvisor.carrierOf(stable))
        assertEquals(AetherProtocol.WG, stable.protocol)
    }

    @Test
    fun unvalidatedInternetDoesNotCountAsCarrierRecovery() {
        val constrained = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 800,
            upstreamKbps = 250,
        )
        val current = AetherSmartAdvisor.profileFor(constrained)
        val unvalidated = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 80_000,
            upstreamKbps = 20_000,
            hasInternet = true,
            internetValidated = false,
        )
        val proposed = AetherSmartAdvisor.profileFor(unvalidated)
        val stable = AetherSmartAdvisor.stabilizeForCurrentProfile(
            current = current,
            proposed = proposed,
            assessment = unvalidated,
        )
        assertEquals(current, stable)
    }

    @Test
    fun smartBlocksOfflineCaptiveAndUnvalidatedNetworks() {
        val offline = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.OFFLINE,
            metered = true,
            downstreamKbps = 0,
            upstreamKbps = 0,
            hasInternet = false,
            internetValidated = false,
        )
        assertNotNull(AetherSmartAdvisor.startBlockReason(offline))

        val captive = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = true,
            downstreamKbps = 20_000,
            upstreamKbps = 5_000,
            hasInternet = true,
            internetValidated = false,
            captivePortal = true,
        )
        assertNotNull(AetherSmartAdvisor.startBlockReason(captive))

        val unvalidatedButInternetCapable = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 0,
            upstreamKbps = 0,
            hasInternet = true,
            internetValidated = false,
        )
        assertNotNull(AetherSmartAdvisor.startBlockReason(unvalidatedButInternetCapable))
    }

    @Test
    fun unvalidatedCellularCanBeAssessedButMustWaitBeforeStarting() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 20_000,
            upstreamKbps = 8_000,
            hasInternet = true,
            internetValidated = false,
        )
        assertNotNull(AetherSmartAdvisor.startBlockReason(assessment))
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON, assessment.recommendedCarrier)
        assertFalse(assessment.preferIranianSni)
        val profile = AetherSmartAdvisor.profileFor(assessment)
        assertEquals(AetherPsiphon.INSIDE, profile.psiphon)
        assertNull(profile.masqueSni)
    }

    @Test
    fun unvalidatedMeteredWifiCanBeAssessedButMustWaitBeforeStarting() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = true,
            downstreamKbps = 20_000,
            upstreamKbps = 8_000,
            hasInternet = true,
            internetValidated = false,
        )
        assertNotNull(AetherSmartAdvisor.startBlockReason(assessment))
        assertEquals(AetherSmartAdvisor.CarrierPath.TOR, assessment.recommendedCarrier)
        val profile = AetherSmartAdvisor.profileFor(assessment)
        assertEquals(AetherTor.INSIDE, profile.tor)
        assertEquals(AetherPsiphon.OFF, profile.psiphon)
        assertEquals(AetherProtocol.MASQUE, profile.protocol)
    }

    @Test
    fun unvalidatedUnmeteredWifiCanBeAssessedButMustWaitBeforeStarting() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 20_000,
            upstreamKbps = 8_000,
            hasInternet = true,
            internetValidated = false,
        )
        assertNotNull(AetherSmartAdvisor.startBlockReason(assessment))
        assertEquals(AetherSmartAdvisor.CarrierPath.PURE, assessment.recommendedCarrier)
        assertEquals(AetherProtocol.MASQUE, assessment.recommendedProtocol)
        assertFalse(assessment.preferIranianSni)
        val profile = AetherSmartAdvisor.profileFor(assessment)
        assertEquals(AetherPsiphon.OFF, profile.psiphon)
        assertEquals(AetherTor.OFF, profile.tor)
        assertNull(profile.masqueSni)
    }

    @Test
    fun roamingCellularIsTreatedAsMeteredForSmartCarrierSelection() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = false,
            downstreamKbps = 900,
            upstreamKbps = 250,
            roaming = true,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON, assessment.recommendedCarrier)
        assertFalse(assessment.preferIranianSni)
        assertTrue(assessment.enableFragment)
    }

    @Test
    fun unknownBandwidthIsNotMisclassifiedAsSlow() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 0,
            upstreamKbps = 0,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PURE, assessment.recommendedCarrier)
        assertEquals(AetherProtocol.MASQUE, assessment.recommendedProtocol)
        assertEquals(AetherTransport.HTTP3, assessment.recommendedTransport)
        assertFalse(assessment.enableFragment)
    }


    @Test
    fun cellularTransportDoesNotPrioritizeRegionalSniWithoutExplicitPreference() {
        val candidates = AetherSmartSniPool.orderedCandidates(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            preferIranian = false,
        )

        assertTrue(candidates.isNotEmpty())
        assertTrue(AetherSmartSniPool.GLOBAL_FALLBACK.contains(candidates.first()))
    }

    @Test
    fun sniPoolCanStayUnsetOnCleanWifi() {
        val sni = AetherSmartSniPool.preferredSni(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            preferIranian = false,
        )
        assertNull(sni)
    }

    @Test
    fun sniPoolIncludesWellKnownIranianServicesAndOnlyValidUniqueHostnames() {
        val candidates = AetherSmartSniPool.allCandidates()
        assertTrue(candidates.contains("www.digikala.com"))
        assertTrue(candidates.contains("www.aparat.com"))
        assertTrue(candidates.contains("www.varzesh3.com"))
        assertTrue(candidates.contains("www.divar.ir"))
        assertTrue(candidates.contains("www.snapp.ir"))
        assertEquals(candidates.size, candidates.distinct().size)
        assertTrue(candidates.all(AetherSmartSniPool::isValidHostname))
    }

    @Test
    fun cellularSniCandidatesPrioritizeIranianDomainsAndRotatePastCurrentSni() {
        val first = AetherSmartSniPool.preferredSni(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            preferIranian = true,
        )
        assertNotNull(first)
        assertTrue(AetherSmartSniPool.IRANIAN_PRIMARY.contains(first))

        val fallback = AetherSmartSniPool.fallbackCandidates(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            preferIranian = true,
            currentSni = first,
        )
        assertTrue(fallback.isNotEmpty())
        assertFalse(fallback.contains(first))
        assertTrue(AetherSmartSniPool.IRANIAN_PRIMARY.contains(fallback.first()))
    }

    @Test
    fun cleanWifiKeepsInitialSniUnsetButUsesGlobalFallbackFirst() {
        assertNull(
            AetherSmartSniPool.preferredSni(
                access = AetherSmartAdvisor.Access.WIFI,
                metered = false,
                preferIranian = false,
            ),
        )
        val fallback = AetherSmartSniPool.fallbackCandidates(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            preferIranian = false,
        )
        assertEquals(AetherSmartSniPool.GLOBAL_FALLBACK.first(), fallback.first())
    }

    @Test
    fun smartStrategyKeyTracksSniButIgnoresCosmeticRemark() {
        val base = AetherSmartAdvisor.profileFor(
            AetherSmartAdvisor.recommendFull(
                access = AetherSmartAdvisor.Access.WIFI,
                metered = false,
                downstreamKbps = 80_000,
                upstreamKbps = 20_000,
            ),
        )
        val renamed = base.copy(remark = "renamed profile")
        val sniChanged = base.copy(
            protocol = AetherProtocol.MASQUE,
            transport = AetherTransport.HTTP2,
            masqueSni = "www.cloudflare.com",
        )
        assertEquals(
            AetherSmartAdvisor.strategyKey(base),
            AetherSmartAdvisor.strategyKey(renamed),
        )
        assertFalse(
            AetherSmartAdvisor.strategyKey(base) ==
                AetherSmartAdvisor.strategyKey(sniChanged),
        )
    }


    @Test
    fun criticallyConstrainedMeteredCellularStartsBothInternalAetherCarriers() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 700,
            upstreamKbps = 180,
            hasInternet = true,
            internetValidated = true,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON_TOR, assessment.recommendedCarrier)
        assertFalse(assessment.preferIranianSni)
        assertTrue(assessment.enableFragment)
        assertEquals(AetherProtocol.MASQUE, assessment.recommendedProtocol)
        assertEquals(AetherTransport.HTTP2, assessment.recommendedTransport)

        val profile = AetherSmartAdvisor.profileFor(assessment, listenPort = 12020)
        assertEquals(AetherPsiphon.INSIDE, profile.psiphon)
        assertEquals(AetherTor.INSIDE, profile.tor)
        assertEquals(12020, profile.listenPort)
        assertEquals(null, profile.endpoint)
        assertTrue(profile.fragment)
        assertNull(profile.masqueSni)
        assertEquals(
            AetherSmartAdvisor.CarrierPath.PSIPHON_TOR,
            AetherSmartAdvisor.carrierOf(profile),
        )
    }

    @Test
    fun combinedInternalCarrierFallsBackToWhicheverBundledRuntimeExists() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 700,
            upstreamKbps = 180,
        )
        assertEquals(
            AetherSmartAdvisor.CarrierPath.PSIPHON_TOR,
            AetherSmartAdvisor.resolveAvailableCarrier(
                assessment,
                psiphonAvailable = true,
                torAvailable = true,
            ).recommendedCarrier,
        )
        assertEquals(
            AetherSmartAdvisor.CarrierPath.PSIPHON,
            AetherSmartAdvisor.resolveAvailableCarrier(
                assessment,
                psiphonAvailable = true,
                torAvailable = false,
            ).recommendedCarrier,
        )
        assertEquals(
            AetherSmartAdvisor.CarrierPath.TOR,
            AetherSmartAdvisor.resolveAvailableCarrier(
                assessment,
                psiphonAvailable = false,
                torAvailable = true,
            ).recommendedCarrier,
        )
        assertEquals(
            AetherSmartAdvisor.CarrierPath.PURE,
            AetherSmartAdvisor.resolveAvailableCarrier(
                assessment,
                psiphonAvailable = false,
                torAvailable = false,
            ).recommendedCarrier,
        )
    }

    @Test
    fun combinedCarrierFailureFallsBackToSingleInternalCarriersBeforePureAether() {
        assertEquals(
            listOf(
                AetherSmartAdvisor.CarrierPath.PSIPHON,
                AetherSmartAdvisor.CarrierPath.TOR,
                AetherSmartAdvisor.CarrierPath.PURE,
            ),
            AetherSmartAdvisor.fallbackOrder(
                AetherSmartAdvisor.CarrierPath.PSIPHON_TOR,
                AetherSmartAdvisor.CarrierPath.PSIPHON,
            ),
        )
    }

    @Test
    fun failedSingleCarrierIsNeverRetriedInsideCombinedFallback() {
        assertEquals(
            listOf(AetherSmartAdvisor.CarrierPath.TOR, AetherSmartAdvisor.CarrierPath.PURE),
            AetherSmartAdvisor.fallbackOrder(
                AetherSmartAdvisor.CarrierPath.PSIPHON,
                AetherSmartAdvisor.CarrierPath.PSIPHON_TOR,
            ),
        )
        assertEquals(
            listOf(AetherSmartAdvisor.CarrierPath.PSIPHON, AetherSmartAdvisor.CarrierPath.PURE),
            AetherSmartAdvisor.fallbackOrder(
                AetherSmartAdvisor.CarrierPath.TOR,
                AetherSmartAdvisor.CarrierPath.PSIPHON_TOR,
            ),
        )
    }


    @Test
    fun dualCarrierIsNotDowngradedByOneSmallBandwidthEstimateChange() {
        val critical = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 700,
            upstreamKbps = 180,
        )
        val current = AetherSmartAdvisor.profileFor(critical)
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON_TOR, AetherSmartAdvisor.carrierOf(current))

        // Download has crossed the dual-entry boundary, but upload is still critically weak.
        val marginal = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 1_100,
            upstreamKbps = 300,
        )
        val proposed = AetherSmartAdvisor.profileFor(marginal)
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON, AetherSmartAdvisor.carrierOf(proposed))

        val stable = AetherSmartAdvisor.stabilizeForCurrentProfile(
            current = current,
            proposed = proposed,
            assessment = marginal,
        )
        assertEquals(current, stable)
    }

    @Test
    fun dualCarrierCanDowngradeAfterBothDirectionsRecoverWithMargin() {
        val critical = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 700,
            upstreamKbps = 180,
        )
        val current = AetherSmartAdvisor.profileFor(critical)
        val recovered = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 1_500,
            upstreamKbps = 400,
            hasInternet = true,
            internetValidated = true,
        )
        val proposed = AetherSmartAdvisor.profileFor(recovered)
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON, AetherSmartAdvisor.carrierOf(proposed))

        val stable = AetherSmartAdvisor.stabilizeForCurrentProfile(
            current = current,
            proposed = proposed,
            assessment = recovered,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PSIPHON, AetherSmartAdvisor.carrierOf(stable))
    }

    @Test
    fun dualCarrierCanAdaptImmediatelyAfterLeavingMeteredCellular() {
        val critical = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.CELLULAR,
            metered = true,
            downstreamKbps = 700,
            upstreamKbps = 180,
        )
        val current = AetherSmartAdvisor.profileFor(critical)
        val wifi = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 20_000,
            upstreamKbps = 8_000,
            hasInternet = true,
            internetValidated = true,
        )
        val proposed = AetherSmartAdvisor.profileFor(wifi)
        val stable = AetherSmartAdvisor.stabilizeForCurrentProfile(
            current = current,
            proposed = proposed,
            assessment = wifi,
        )
        assertEquals(AetherSmartAdvisor.CarrierPath.PURE, AetherSmartAdvisor.carrierOf(stable))
    }

    @Test
    fun measuredPoorQualityPromotesPureWireGuardToMasqueHttp2() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 20_000,
            upstreamKbps = 8_000,
        )
        val current = AetherSmartAdvisor.profileFor(assessment)
        assertEquals(AetherProtocol.WG, current.protocol)

        val tuned = AetherSmartAdvisor.applyMeasuredQuality(
            current,
            assessment,
            qualitySnapshot(
                tcpMs = 820,
                jitterMs = 190,
                probeFailurePercent = 25,
                score = 28,
                samples = 4,
            ),
        )

        assertEquals(AetherProtocol.MASQUE, tuned.protocol)
        assertEquals(AetherTransport.HTTP2, tuned.transport)
        assertEquals(AetherScanMode.FULL, tuned.scanMode)
    }

    @Test
    fun measuredHealthyQualityCanPreferHttp3ForPureMasqueProfile() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 20_000,
            upstreamKbps = 8_000,
        )
        val current = AetherProfile(
            protocol = AetherProtocol.MASQUE,
            transport = AetherTransport.HTTP2,
            scanMode = AetherScanMode.FULL,
            listenPort = 10819,
        )

        val tuned = AetherSmartAdvisor.applyMeasuredQuality(
            current,
            assessment,
            qualitySnapshot(
                tcpMs = 55,
                jitterMs = 5,
                probeFailurePercent = 0,
                score = 97,
                samples = 4,
            ),
        )

        assertEquals(AetherTransport.HTTP3, tuned.transport)
        assertEquals(AetherScanMode.FULL, tuned.scanMode)
    }

    @Test
    fun measuredQualityDoesNotChangeProfileWhenThereAreTooFewSamples() {
        val assessment = AetherSmartAdvisor.recommendFull(
            access = AetherSmartAdvisor.Access.WIFI,
            metered = false,
            downstreamKbps = 20_000,
            upstreamKbps = 8_000,
        )
        val current = AetherSmartAdvisor.profileFor(assessment)

        val tuned = AetherSmartAdvisor.applyMeasuredQuality(
            current,
            assessment,
            qualitySnapshot(
                tcpMs = 900,
                jitterMs = 200,
                probeFailurePercent = 75,
                score = 5,
                samples = 1,
            ),
        )

        assertEquals(current, tuned)
    }

    @Test
    fun recoveryPrioritizesLastVerifiedProfileAndDeduplicatesStrategies() {
        val failed = AetherProfile(
            protocol = AetherProtocol.WG,
            transport = AetherTransport.HTTP3,
            remark = "failed",
        )
        val lastVerified = AetherProfile(
            protocol = AetherProtocol.MASQUE,
            transport = AetherTransport.HTTP2,
            remark = "last-known-good",
            masqueSni = "one.example",
        )
        val duplicateOfLastGood = lastVerified.copy(remark = "same-strategy")
        val alternative = AetherProfile(
            protocol = AetherProtocol.MASQUE,
            transport = AetherTransport.HTTP3,
            remark = "alternative",
            masqueSni = "two.example",
        )

        val ordered = AetherSmartAdvisor.recoveryCandidates(
            lastVerified = lastVerified,
            failed = failed,
            fallbacks = listOf(duplicateOfLastGood, failed, alternative),
        )

        assertEquals(listOf(lastVerified, alternative), ordered)
    }

    @Test
    fun recoveryDoesNotRetryLastVerifiedWhenItIsTheFailedRoute() {
        val failed = AetherProfile(
            protocol = AetherProtocol.MASQUE,
            transport = AetherTransport.HTTP2,
        )
        val alternative = AetherProfile(
            protocol = AetherProtocol.WG,
            transport = AetherTransport.HTTP3,
        )

        val ordered = AetherSmartAdvisor.recoveryCandidates(
            lastVerified = failed,
            failed = failed,
            fallbacks = listOf(alternative),
        )

        assertEquals(listOf(alternative), ordered)
    }

    private fun qualitySnapshot(
        tcpMs: Long?,
        jitterMs: Long?,
        probeFailurePercent: Int?,
        score: Int?,
        samples: Int,
    ) = AetherSmartDiagnostics.Snapshot(
        networkType = "Wi-Fi",
        metered = false,
        validated = true,
        captivePortal = false,
        downstreamKbps = 20_000,
        upstreamKbps = 8_000,
        mtu = 1500,
        dnsServerCount = 2,
        routeCount = 2,
        defaultRouteCount = 1,
        ipv4Available = true,
        ipv6Available = true,
        ipv4Reachable = true,
        ipv6Reachable = true,
        dnsResolveDurationMs = 12,
        averageTcpConnectMs = tcpMs,
        httpsResponseMs = 90,
        httpsReachable = true,
        jitterMs = jitterMs,
        tcpProbeFailurePercent = probeFailurePercent,
        sampleCount = samples,
        qualityScore = score,
        measuredAtEpochMs = 1L,
    )


}
