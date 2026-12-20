package dev.cluvex.zedsecure.core

import com.roohvpn.ghost.GhostModConfig
import dev.cluvex.zedsecure.domain.config.SingBoxTuning
import dev.cluvex.zedsecure.domain.config.XrayJsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostCoreAdaptersTest {

    @Test
    fun xrayAdapterPreservesProfileWhenGhostIsDisabled() {
        val original = XrayJsonBuilder.BuildOptions(
            fragmentEnabled = false,
            ghostFingerprint = "firefox",
        )

        assertEquals(original, XrayGhostAdapter.apply(original, GhostModConfig()))
    }

    @Test
    fun xrayAdapterAppliesOnlySelectedFragmentAndFingerprintSettings() {
        val original = XrayJsonBuilder.BuildOptions(
            fragmentEnabled = false,
            ghostFingerprint = null,
        )
        val ghost = GhostModConfig(
            enabled = true,
            manual = GhostModConfig.Manual(
                fragmentation = true,
                utlsMimicry = true,
                utlsFingerprint = "firefox",
            ),
        )

        val adapted = XrayGhostAdapter.apply(original, ghost)

        assertTrue(adapted.fragmentEnabled)
        assertEquals("firefox", adapted.ghostFingerprint)
        assertTrue(adapted.ghostZxContentGuardRules.isEmpty())
    }

    @Test
    fun xrayAdapterDoesNotDisableExistingFragmentation() {
        val original = XrayJsonBuilder.BuildOptions(fragmentEnabled = true)
        val ghost = GhostModConfig(
            enabled = true,
            manual = GhostModConfig.Manual(fragmentation = false, utlsMimicry = false),
        )

        assertTrue(XrayGhostAdapter.apply(original, ghost).fragmentEnabled)
    }

    @Test
    fun xrayAdapterPreservesFingerprintWhenGhostUTlsIsNotRequested() {
        val original = XrayJsonBuilder.BuildOptions(
            fragmentEnabled = false,
            ghostFingerprint = "firefox",
        )
        val ghost = GhostModConfig(
            enabled = true,
            manual = GhostModConfig.Manual(
                fragmentation = false,
                utlsMimicry = false,
            ),
        )

        val adapted = XrayGhostAdapter.apply(original, ghost)

        assertEquals(original, adapted)
    }

    @Test
    fun singBoxAdapterPreservesUserTuningWhenGhostIsDisabled() {
        val base = SingBoxTuning(
            tlsFragment = false,
            tlsRecordFragment = false,
            utlsFingerprint = "firefox",
            overrideTlsOptions = true,
        )

        assertEquals(base, SingBoxGhostAdapter.apply(base, GhostModConfig()))
    }

    @Test
    fun singBoxAdapterMarksOnlyExplicitGhostTlsRequestsForOverride() {
        val base = SingBoxTuning(
            tlsFragment = false,
            tlsRecordFragment = false,
            utlsFingerprint = "firefox",
        )
        val enabled = GhostModConfig(
            enabled = true,
            manual = GhostModConfig.Manual(
                fragmentation = true,
                utlsMimicry = true,
                utlsFingerprint = "chrome",
            ),
        )
        val disabledTls = GhostModConfig(
            enabled = true,
            manual = GhostModConfig.Manual(
                fragmentation = false,
                utlsMimicry = false,
            ),
        )

        val adapted = SingBoxGhostAdapter.apply(base, enabled)
        val noTlsOverride = SingBoxGhostAdapter.apply(base, disabledTls)

        assertTrue(adapted.tlsFragment)
        assertTrue(adapted.tlsRecordFragment)
        assertEquals("chrome", adapted.utlsFingerprint)
        assertTrue(adapted.overrideTlsOptions)
        assertEquals(base, noTlsOverride)
    }

    @Test
    fun lifecycleOnlyAdaptersLeaveTheirProfilesUnchangedAndReportUnsupported() {
        val profile = "imported-profile"
        val adapters: List<LifecycleOnlyGhostAdapter> = listOf(
            OpenConnectGhostAdapter,
            PsiphonGhostAdapter,
            TorGhostAdapter,
            SshGhostAdapter,
            DnsTunnelGhostAdapter,
            MasterDnsGhostAdapter,
        )

        adapters.forEach { adapter ->
            assertEquals(profile, adapter.apply(profile))
            assertTrue(adapter.report().features.all {
                it.state == GhostCoreAdapterCatalog.State.LIFECYCLE_ONLY
            })
        }
    }

    @Test
    fun systemIkev2IsExplicitlyUnsupportedByGhostAdapterCatalog() {
        assertTrue(SystemIkev2GhostAdapter.report().features.all {
            it.state == GhostCoreAdapterCatalog.State.NOT_SUPPORTED
        })
    }

    @Test
    fun crossChainAdapterBuildsEachMemberIndependently() {
        val carrierFlags = mutableListOf<Boolean>()
        val (inner, outer) = CrossChainGhostAdapter.applyMembers("inner-profile", "outer-profile") { profile, isCarrier ->
            carrierFlags += isCarrier
            "$profile:$isCarrier"
        }

        assertEquals("inner-profile:false", inner)
        assertEquals("outer-profile:true", outer)
        assertEquals(listOf(false, true), carrierFlags)
        assertTrue(CrossChainGhostAdapter.report().features.all {
            it.state == GhostCoreAdapterCatalog.State.DELEGATED
        })
    }
}
