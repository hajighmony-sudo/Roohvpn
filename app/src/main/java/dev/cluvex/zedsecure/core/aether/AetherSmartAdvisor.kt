package dev.cluvex.zedsecure.core.aether

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Privacy-preserving local network advisor for the Aether Smart server entry.
 *
 * It reads only the active network's transport, metered state and OS-reported bandwidth.
 * It never reads phone number, IMSI, ICCID, SIM serial, contacts, location or carrier account data.
 * Network measurements are hints, not proof that a particular endpoint/SNI is reachable.
 */
object AetherSmartAdvisor {
    enum class Access { WIFI, CELLULAR, ETHERNET, OTHER, OFFLINE }

    data class Assessment(
        val access: Access,
        val metered: Boolean,
        val downstreamKbps: Int,
        val upstreamKbps: Int,
        val recommendedProtocol: AetherProtocol,
        val recommendedTransport: AetherTransport,
        val reason: String,
    )

    /**
     * Create a no-manual-config starting profile from coarse Android network capabilities.
     * Endpoint and SNI intentionally remain unset: the native Aether scanner must discover and
     * validate a reachable gateway on the current network instead of guessing a hostname.
     */
    fun createProfile(context: Context, listenPort: Int = 10819): AetherProfile {
        return profileFor(assess(context), listenPort)

    }

    internal fun profileFor(assessment: Assessment, listenPort: Int = 10819): AetherProfile =
        AetherProfile(
            remark = "Aether Smart",
            protocol = assessment.recommendedProtocol,
            transport = assessment.recommendedTransport,
            scanMode = AetherScanMode.BALANCED,
            ipVersion = AetherIpVersion.AUTO,
            endpoint = null,
            innerEndpoint = null,
            masqueSni = null,
            listenPort = listenPort.coerceIn(1024, 65532),
            tor = AetherTor.OFF,
            psiphon = AetherPsiphon.OFF,
        )
    }

    fun assess(context: Context): Assessment {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork
            ?: return offline()
        val caps = manager.getNetworkCapabilities(network)
            ?: return offline()
        val access = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Access.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Access.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Access.ETHERNET
            else -> Access.OTHER
        }
        val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        val down = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
        val up = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0)

        // Start from conservative, broadly compatible defaults. The real scan remains responsible
        // for choosing a working peer; reported bandwidth alone cannot establish reachability.
        val recommendation = recommend(access, metered, down)
        val protocol = recommendation.first
        val transport = recommendation.second
        val reason = when {
            access == Access.CELLULAR && metered ->
                "شبکه موبایل و احتمال محدودیت مصرف؛ MASQUE برای مرحله اسکن پیشنهاد می‌شود."
            access == Access.CELLULAR && down in 1 until 5_000 ->
                "پهنای‌باند گزارش‌شده موبایل پایین است؛ مسیرهای سبک‌تر در اولویت اسکن قرار می‌گیرند."
            access == Access.WIFI ->
                "شبکه Wi‑Fi فعال است؛ WireGuard به‌عنوان گزینه اولیه و اسکن خودکار پیشنهاد می‌شود."
            access == Access.ETHERNET ->
                "شبکه Ethernet فعال است؛ WireGuard به‌عنوان گزینه اولیه پیشنهاد می‌شود."
            else ->
                "نوع شبکه مشخص نیست؛ تنظیمات پیش‌فرض Aether استفاده می‌شود."
        }
        return Assessment(access, metered, down, up, protocol, transport, reason)
    }

    internal fun recommend(
        access: Access,
        metered: Boolean,
        downstreamKbps: Int,
    ): Pair<AetherProtocol, AetherTransport> {
        val protocol = if (
            access == Access.CELLULAR && (metered || downstreamKbps in 1 until 5_000)
        ) AetherProtocol.MASQUE else AetherProtocol.WG
        return protocol to AetherTransport.HTTP3
    }

    private fun offline() = Assessment(
        access = Access.OFFLINE,
        metered = true,
        downstreamKbps = 0,
        upstreamKbps = 0,
        recommendedProtocol = AetherProtocol.WG,
        recommendedTransport = AetherTransport.HTTP3,
        reason = "شبکه فعالی در دسترس نیست؛ پس از اتصال شبکه دوباره ارزیابی کنید.",
    )
}
