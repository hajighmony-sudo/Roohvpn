package dev.cluvex.zedsecure.core.aether

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AetherSmartDiagnosticsTest {

    @Test
    fun deviceChargeDeltaReportsDropInRemainingCharge() {
        assertEquals(125L, AetherSmartDiagnostics.deviceChargeDeltaUah(4_000, 3_875))
    }

    @Test
    fun deviceChargeDeltaReportsIncreaseWhileCharging() {
        assertEquals(-250L, AetherSmartDiagnostics.deviceChargeDeltaUah(3_500, 3_750))
    }

    @Test
    fun deviceChargeDeltaIsUnavailableWithoutBothValidSamples() {
        assertNull(AetherSmartDiagnostics.deviceChargeDeltaUah(null, 3_000))
        assertNull(AetherSmartDiagnostics.deviceChargeDeltaUah(3_000, null))
        assertNull(AetherSmartDiagnostics.deviceChargeDeltaUah(0, 3_000))
        assertNull(AetherSmartDiagnostics.deviceChargeDeltaUah(3_000, -1))
    }
}
