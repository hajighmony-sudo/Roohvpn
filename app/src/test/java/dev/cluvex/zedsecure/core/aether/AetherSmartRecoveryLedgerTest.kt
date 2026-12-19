package dev.cluvex.zedsecure.core.aether

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AetherSmartRecoveryLedgerTest {

    private fun profile(name: String, protocol: AetherProtocol) = AetherProfile(
        remark = name,
        protocol = protocol,
        transport = AetherTransport.HTTP2,
        masqueSni = if (protocol == AetherProtocol.MASQUE) "$name.example" else null,
    )

    @Test
    fun previouslyUsedLastGoodRouteCanStillBeRetriedOnceAfterAnotherRouteFails() {
        val ledger = AetherSmartRecoveryLedger()
        val lastGood = profile("verified", AetherProtocol.MASQUE)
        val failed = profile("failed", AetherProtocol.WG)

        ledger.reset(lastGood)

        assertTrue(ledger.shouldAttempt(failed, lastGood, lastGood))
        assertFalse(ledger.shouldAttempt(failed, lastGood, lastGood))
    }

    @Test
    fun rollbackIsAvailableAgainForANewFailedRoutePair() {
        val ledger = AetherSmartRecoveryLedger()
        val lastGood = profile("verified", AetherProtocol.MASQUE)
        val firstFailure = profile("failed-one", AetherProtocol.WG)
        val secondFailure = profile("failed-two", AetherProtocol.WG)

        ledger.reset(lastGood)

        assertTrue(ledger.shouldAttempt(firstFailure, lastGood, lastGood))
        assertTrue(ledger.shouldAttempt(secondFailure, lastGood, lastGood))
    }

    @Test
    fun aProfileCannotRollbackToItself() {
        val ledger = AetherSmartRecoveryLedger()
        val current = profile("same", AetherProtocol.MASQUE)

        ledger.reset(current)

        assertFalse(ledger.shouldAttempt(current, current, current))
    }

    @Test
    fun ordinaryFallbackStrategiesAreAttemptedOnlyOncePerCycle() {
        val ledger = AetherSmartRecoveryLedger()
        val failed = profile("failed", AetherProtocol.WG)
        val fallback = profile("fallback", AetherProtocol.MASQUE)

        ledger.reset(failed)

        assertTrue(ledger.shouldAttempt(failed, fallback, null))
        assertFalse(ledger.shouldAttempt(failed, fallback, null))
    }

    @Test
    fun resetStartsANewAssessmentCycle() {
        val ledger = AetherSmartRecoveryLedger()
        val failed = profile("failed", AetherProtocol.WG)
        val fallback = profile("fallback", AetherProtocol.MASQUE)

        ledger.reset(failed)
        assertTrue(ledger.shouldAttempt(failed, fallback, null))

        ledger.reset(failed)
        assertTrue(ledger.shouldAttempt(failed, fallback, null))
    }
}
