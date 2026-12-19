package dev.cluvex.zedsecure.core.aether

/**
 * Curated SNI candidates for Aether Smart.
 *
 * These are hostname hints only. A hostname being popular or resolving successfully does not
 * mean its server accepts a particular MASQUE gateway or that it is reachable on every carrier.
 * Aether's native scanner and the final tunnel-readiness check remain authoritative.
 *
 * The pool is grouped so the advisor can prioritize familiar Iranian service domains on
 * constrained cellular links while keeping global fallbacks for clean or unknown networks.
 */
object AetherSmartSniPool {

    /** Mobile-network and access-provider portals. */
    val IRANIAN_MOBILE: List<String> = listOf(
        "www.mci.ir",
        "my.mci.ir",
        "www.irancell.ir",
        "my.irancell.ir",
        "www.rightel.ir",
        "my.rightel.ir",
        "www.shatel.ir",
        "www.asiatech.ir",
        "www.parsnet.ir",
        "www.hiweb.ir",
    )

    /** Iranian shopping, delivery, classifieds and consumer-service domains. */
    val IRANIAN_SERVICES: List<String> = listOf(
        "www.digikala.com",
        "cdn.digikala.com",
        "static.digikala.com",
        "www.divar.ir",
        "www.sheypoor.com",
        "www.snapp.ir",
        "www.tapsi.ir",
        "www.torob.com",
        "www.basalam.com",
        "www.okala.com",
        "www.bama.ir",
        "www.cafebazaar.ir",
        "cafebazaar.ir",
        "www.myket.ir",
        "www.alibaba.ir",
        "www.flightio.com",
        "www.snapptrip.com",
        "www.jobinja.ir",
        "www.emalls.ir",
    )

    /** Iranian video, sports, technology and messaging services. */
    val IRANIAN_MEDIA: List<String> = listOf(
        "www.aparat.com",
        "www.varzesh3.com",
        "www.filimo.com",
        "www.namava.ir",
        "www.telewebion.com",
        "www.namasha.com",
        "www.zoomit.ir",
        "www.zoomg.ir",
        "www.rubika.ir",
        "www.eitaa.com",
        "www.bale.ai",
        "web.rubika.ir",
        "www.igap.net",
        "www.soroush-app.ir",
        "www.ninisite.com",
    )

    /** Iranian news and public-information websites. */
    val IRANIAN_NEWS: List<String> = listOf(
        "www.irna.ir",
        "www.isna.ir",
        "www.mehrnews.com",
        "www.tasnimnews.com",
        "www.farsnews.ir",
        "www.hamshahrionline.ir",
        "www.entekhab.ir",
        "www.tabnak.ir",
        "www.yjc.ir",
        "www.khabaronline.ir",
        "www.khabarfoori.com",
        "www.sharghdaily.com",
    )

    /**
     * Backward-compatible flat list. Existing callers and diagnostics can keep using
     * IRANIAN_PRIMARY while new callers use the categorized groups.
     */
    val IRANIAN_PRIMARY: List<String> = (
        IRANIAN_SERVICES + IRANIAN_MEDIA + IRANIAN_NEWS + IRANIAN_MOBILE +
            listOf(
                "www.bankmellat.ir",
                "www.bmi.ir",
                "www.parsian-bank.ir",
                "www.samanbank.com",
                "www.tejaratbank.ir",
                "www.shaparak.ir",
                "pep.shaparak.ir",
                "sep.shaparak.ir",
            )
        ).distinct()

    /** Global fallback hostnames, primarily Cloudflare-operated public services. */
    val GLOBAL_FALLBACK: List<String> = listOf(
        "speed.cloudflare.com",
        "static.cloudflareinsights.com",
        "ajax.cloudflare.com",
        "developers.cloudflare.com",
        "www.cloudflare.com",
        "cloudflare.com",
        "blog.cloudflare.com",
        "api.cloudflare.com",
        "cdnjs.cloudflare.com",
        "www.microsoft.com",
        "www.office.com",
        "www.bing.com",
        "www.apple.com",
        "www.icloud.com",
    )

    private val HOST_LABEL = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")

    /**
     * Choose the first candidate for a fresh profile.
     *
     * Preserve the existing no-forced-SNI behavior on clean Wi-Fi/Ethernet. When the advisor
     * explicitly prefers Iranian SNI, the ordered pool is selected according to the underlay.
     */
    fun preferredSni(
        access: AetherSmartAdvisor.Access,
        metered: Boolean,
        preferIranian: Boolean,
        forceIranian: Boolean = false,
    ): String? {
        if (!preferIranian && !forceIranian) return null
        return orderedCandidates(
            access = access,
            metered = metered,
            preferIranian = preferIranian,
            forceIranian = forceIranian,
        ).firstOrNull()
    }

    /**
     * Return ordered alternatives after a failed SNI attempt. Clean Wi-Fi/Ethernet tries global
     * candidates first; cellular or explicitly restricted profiles prioritize Iranian domains.
     */
    fun fallbackCandidates(
        access: AetherSmartAdvisor.Access,
        metered: Boolean,
        preferIranian: Boolean,
        currentSni: String? = null,
    ): List<String> = orderedCandidates(
        access = access,
        metered = metered,
        preferIranian = preferIranian,
    ).filterNot { it.equals(currentSni?.trim(), ignoreCase = true) }

    /** Stable network-aware ordering shared by profile creation and fallback. */
    fun orderedCandidates(
        access: AetherSmartAdvisor.Access,
        metered: Boolean,
        preferIranian: Boolean,
        forceIranian: Boolean = false,
    ): List<String> {
        if (access == AetherSmartAdvisor.Access.OFFLINE) return emptyList()

        val iranian = when (access) {
            AetherSmartAdvisor.Access.CELLULAR ->
                IRANIAN_MOBILE + IRANIAN_PRIMARY
            AetherSmartAdvisor.Access.WIFI,
            AetherSmartAdvisor.Access.ETHERNET ->
                IRANIAN_PRIMARY + IRANIAN_MOBILE
            else ->
                IRANIAN_PRIMARY + IRANIAN_MOBILE
        }
        val iranianFirst = forceIranian || preferIranian ||
            (access == AetherSmartAdvisor.Access.CELLULAR && metered)
        val combined = if (iranianFirst) {
            iranian + GLOBAL_FALLBACK
        } else {
            GLOBAL_FALLBACK + iranian
        }

        return combined.asSequence()
            .map { it.trim().lowercase() }
            .filter(::isValidHostname)
            .distinct()
            .toList()
    }

    /** Reject malformed values before a candidate can become a TLS server name. */
    fun isValidHostname(value: String): Boolean {
        val hostname = value.trim().lowercase()
        if (
            hostname.isEmpty() ||
            hostname.length > 253 ||
            hostname.startsWith(".") ||
            hostname.endsWith(".") ||
            hostname.contains("..")
        ) return false

        val labels = hostname.split('.')
        return labels.size >= 2 && labels.all { label ->
            label.length in 1..63 && HOST_LABEL.matches(label)
        }
    }

    /** All unique SNI hints, useful for diagnostics and UI. */
    fun allCandidates(): List<String> = (IRANIAN_PRIMARY + GLOBAL_FALLBACK)
        .filter(::isValidHostname)
        .distinct()
}
