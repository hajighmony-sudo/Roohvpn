package dev.cluvex.zedsecure.core.aether

/**
 * Curated SNI candidates for Aether Smart (no-config) profiles.
 *
 * Priority is Iranian popular / domestic services that are usually reachable
 * and useful for MASQUE domain-fronting style SNI selection. Cloudflare
 * hostnames are kept as a safe global fallback when Iranian SNIs are not
 * preferred or when the scanner should stay neutral.
 *
 * These are hints only. The native Aether scanner still validates reachability.
 * Nothing here is a hardcoded endpoint or a substitute for a successful scan.
 */
object AetherSmartSniPool {

    /** Well-known Iranian hostnames commonly left open and useful as SNI. */
    val IRANIAN_PRIMARY: List<String> = listOf(
        "www.digikala.com",
        "cdn.digikala.com",
        "static.digikala.com",
        "www.aparat.com",
        "www.varzesh3.com",
        "www.divar.ir",
        "www.sheypoor.com",
        "www.snapp.ir",
        "www.tapsi.ir",
        "www.torob.com",
        "www.basalam.com",
        "www.okala.com",
        "www.bama.ir",
        "www.irna.ir",
        "www.isna.ir",
        "www.mehrnews.com",
        "www.farsnews.ir",
        "www.hamshahrionline.ir",
        "www.entekhab.ir",
        "www.tabnak.ir",
        "www.yjc.ir",
        "www.bankmellat.ir",
        "www.bmi.ir",
        "www.parsian-bank.ir",
        "www.samanbank.com",
        "www.tejaratbank.ir",
        "www.shaparak.ir",
        "pep.shaparak.ir",
        "sep.shaparak.ir",
    )

    /** Global Cloudflare hostnames that are frequently allowed and stable. */
    val GLOBAL_FALLBACK: List<String> = listOf(
        "speed.cloudflare.com",
        "static.cloudflareinsights.com",
        "ajax.cloudflare.com",
        "developers.cloudflare.com",
        "www.cloudflare.com",
        "blog.cloudflare.com",
    )

    /**
     * Pick a preferred SNI for the given network assessment.
     *
     * - On cellular / restricted-looking networks prefer Iranian primary SNIs.
     * - On clean Wi-Fi / Ethernet leave SNI unset (null) so the native scanner
     *   can discover without bias, unless [forceIranian] is true.
     * - Returns null when the caller should not pin any SNI.
     */
    fun preferredSni(
        access: AetherSmartAdvisor.Access,
        metered: Boolean,
        preferIranian: Boolean,
        forceIranian: Boolean = false,
    ): String? {
        if (!preferIranian && !forceIranian) return null
        if (access == AetherSmartAdvisor.Access.OFFLINE) return null

        val pool = when {
            forceIranian || access == AetherSmartAdvisor.Access.CELLULAR || metered ->
                IRANIAN_PRIMARY
            else ->
                IRANIAN_PRIMARY + GLOBAL_FALLBACK
        }
        if (pool.isEmpty()) return null
        // Deterministic first entry keeps tests stable; scanner may still override.
        return pool.first()
    }

    /** All SNIs the smart path may ever suggest (for UI / diagnostics). */
    fun allCandidates(): List<String> = (IRANIAN_PRIMARY + GLOBAL_FALLBACK).distinct()
}
