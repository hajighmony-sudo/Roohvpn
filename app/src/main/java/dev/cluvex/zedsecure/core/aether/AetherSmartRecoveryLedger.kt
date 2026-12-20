package dev.cluvex.zedsecure.core.aether

/**
 * Tracks fallback attempts without suppressing a rollback to a route that was previously verified.
 *
 * Normal strategies are tried once per network-assessment cycle. A last-known-good profile may
 * be retried once for each distinct failed-profile -> rollback-profile pair, even though its
 * strategy was already used earlier in the session.
 */
class AetherSmartRecoveryLedger {

    private val attemptedStrategies = mutableSetOf<String>()
    private val attemptedRollbackPairs = mutableSetOf<Pair<AetherProfile, AetherProfile>>()

    @Synchronized
    fun reset(initialProfile: AetherProfile? = null) {
        attemptedStrategies.clear()
        attemptedRollbackPairs.clear()
        initialProfile?.let { attemptedStrategies += AetherSmartAdvisor.strategyKey(it) }
    }

    @Synchronized
    fun shouldAttempt(
        failedProfile: AetherProfile,
        candidate: AetherProfile,
        lastVerifiedProfile: AetherProfile?,
    ): Boolean {
        val failedKey = AetherSmartAdvisor.strategyKey(failedProfile)
        val candidateKey = AetherSmartAdvisor.strategyKey(candidate)
        val verifiedKey = lastVerifiedProfile?.let(AetherSmartAdvisor::strategyKey)

        if (verifiedKey != null && candidateKey == verifiedKey && candidateKey != failedKey) {
            return attemptedRollbackPairs.add(failedProfile to candidate)
        }
        return attemptedStrategies.add(candidateKey)
    }
}
