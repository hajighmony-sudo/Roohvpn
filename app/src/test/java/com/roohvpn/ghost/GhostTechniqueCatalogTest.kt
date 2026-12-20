package com.roohvpn.ghost

import com.roohvpn.ghost.engine.GhostTechniqueCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostTechniqueCatalogTest {

    @Test
    fun onlyAdapterBackedOptionsAreMarkedExecutable() {
        val actionable = GhostTechniqueCatalog.forIntensity(100).map { it.id }.toSet()

        assertEquals(
            setOf(
                GhostTechniqueCatalog.TechniqueId.FRAGMENT_BASIC,
                GhostTechniqueCatalog.TechniqueId.UTLS_ROTATE,
            ),
            actionable,
        )
        assertTrue(GhostTechniqueCatalog.all.filter { !it.executable }.isNotEmpty())
    }

    @Test
    fun configuredUnsupportedOptionsAreNotReturnedAsExecutable() {
        val config = GhostModConfig(
            enabled = true,
            intensity = 95,
            manual = GhostModConfig.Manual(
                fragmentation = true,
                utlsMimicry = true,
                desynchronization = true,
                ttlFakePackets = true,
                decoyCdnEnabled = true,
                iranianMorphing = true,
                hybridDecoy = true,
                junkShape = true,
                doubleHop = true,
            ),
        )

        val configured = GhostTechniqueCatalog.forConfig(config).toSet()
        val unsupported = GhostTechniqueCatalog.unsupportedForConfig(config).toSet()

        assertEquals(
            setOf(
                GhostTechniqueCatalog.TechniqueId.FRAGMENT_BASIC,
                GhostTechniqueCatalog.TechniqueId.UTLS_ROTATE,
            ),
            configured,
        )
        assertTrue(unsupported.contains(GhostTechniqueCatalog.TechniqueId.DESYNC_FAKE))
        assertTrue(unsupported.contains(GhostTechniqueCatalog.TechniqueId.DECOY_CDN))
        assertTrue(unsupported.contains(GhostTechniqueCatalog.TechniqueId.DUAL_PATH_RACE))
        assertFalse(configured.any { it in unsupported })
    }

    @Test
    fun disabledGhostProducesNoActionableTechniques() {
        assertTrue(GhostTechniqueCatalog.forConfig(GhostModConfig()).isEmpty())
    }
}
