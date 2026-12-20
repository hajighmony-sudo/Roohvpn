package com.roohvpn.aether

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager
import com.roohvpn.aether.AetherSmartPolicy.DialModePreset
import com.roohvpn.aether.AetherSmartPolicy.IpVersion
import com.roohvpn.aether.AetherSmartPolicy.MasqueTransport
import com.roohvpn.aether.AetherSmartPolicy.Protocol
import com.roohvpn.aether.AetherSmartPolicy.ProfileHints
import com.roohvpn.aether.AetherSmartPolicy.SniMode
import com.roohvpn.aether.AetherSmartPolicy.Underlay

/**
 * همه فیلدهای اتر (به‌جز پروتکل دستی) از اینترنت کاربر پر می‌شوند.
 * protocolSelection: null یا AUTO → انتخاب خودکار پروتکل.
 */
object AetherNetworkAutofill {

    enum class ProtocolSelection {
        AUTO, WG, MASQUE, GOOL, MIM, WIW
    }

    data class NetworkSnapshot(
        val cellular: Boolean,
        val wifi: Boolean,
        val downstreamKbps: Int,
        val upstreamKbps: Int,
        val operator: String?,
        val mccMnc: String?,
        val roaming: Boolean,
        val hasIpv4: Boolean,
        val hasIpv6: Boolean,
        val validated: Boolean,
        val preferIran: Boolean,
        val dpiScore: Int,
    )

    fun snapshot(context: Context, dpiScore: Int = 0): NetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val net = cm.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        val lp = net?.let { cm.getLinkProperties(it) }
        val cellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val op = tm?.networkOperatorName
        val mccMnc = tm?.networkOperator
        val addrs = lp?.linkAddresses?.map { it.address.hostAddress.orEmpty() }.orEmpty()
        val preferIran = cellular || op.orEmpty().contains("iran", true) ||
            listOf("mci", "irancell", "rightel", "همراه", "ایرانسل").any {
                op.orEmpty().lowercase().contains(it)
            }
        return NetworkSnapshot(
            cellular = cellular,
            wifi = wifi,
            downstreamKbps = caps?.linkDownstreamBandwidthKbps ?: 0,
            upstreamKbps = caps?.linkUpstreamBandwidthKbps ?: 0,
            operator = op,
            mccMnc = mccMnc,
            roaming = tm?.isNetworkRoaming == true,
            hasIpv4 = addrs.any { it.contains('.') && !it.contains(':') },
            hasIpv6 = addrs.any { it.contains(':') },
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            preferIran = preferIran,
            dpiScore = dpiScore,
        )
    }

    fun autoProtocol(snap: NetworkSnapshot): Protocol = when {
        snap.dpiScore >= 75 -> Protocol.GOOL
        snap.dpiScore >= 55 -> Protocol.MASQUE
        snap.wifi && snap.downstreamKbps in 1 until 3_000 -> Protocol.MASQUE
        snap.downstreamKbps >= 20_000 && snap.dpiScore < 30 -> Protocol.WG
        snap.cellular -> Protocol.MASQUE
        else -> Protocol.MASQUE
    }

    fun build(
        context: Context,
        protocolSelection: ProtocolSelection = ProtocolSelection.AUTO,
        dpiScore: Int = 0,
        useDualPath: Boolean = true,
    ): Pair<ProfileHints, Map<String, Any>> {
        val snap = snapshot(context, dpiScore)
        val protocol = when (protocolSelection) {
            ProtocolSelection.AUTO -> autoProtocol(snap)
            ProtocolSelection.WG -> Protocol.WG
            ProtocolSelection.MASQUE -> Protocol.MASQUE
            ProtocolSelection.GOOL -> Protocol.GOOL
            ProtocolSelection.MIM -> Protocol.MIM
            ProtocolSelection.WIW -> Protocol.WIW
        }

        val dial = when {
            snap.dpiScore >= 60 -> DialModePreset.DECOY222_AUTO
            snap.dpiScore >= 35 -> DialModePreset.OOB_0_0
            snap.preferIran -> DialModePreset.OOB_0
            else -> DialModePreset.OFF
        }

        val underlay = when {
            snap.dpiScore >= 80 -> Underlay.PSIPHON
            else -> Underlay.NONE
        }

        val ip = when {
            snap.hasIpv6 && snap.hasIpv4 -> IpVersion.DUAL
            snap.hasIpv6 -> IpVersion.V6
            else -> IpVersion.V4
        }

        val seed = (System.currentTimeMillis() / 600_000).toInt() // SNI weather ~10min
        val sni = AetherIranCatalog.pickSni(snap.preferIran || snap.dpiScore >= 40, seed)
        val dnsOrder = AetherIranCatalog.pickDns(snap.preferIran, seed)

        val mode = AetherAntiDpiStrategy.pickMode(snap.dpiScore, preferHybrid = snap.dpiScore >= 70)
        val dual = if (useDualPath && snap.dpiScore >= 45) AetherAntiDpiStrategy.dualPathDefault() else null

        val hints = ProfileHints(
            protocol = protocol,
            masqueTransport = if (snap.dpiScore >= 50) MasqueTransport.H2 else MasqueTransport.AUTO,
            ipVersion = ip,
            sniMode = SniMode.AUTO,
            sniManual = sni,
            dialMode = dial,
            underlay = underlay,
            scanOnEmptyEndpoint = true,
            preferLastGoodEndpoint = true,
            fragmentation = snap.dpiScore >= 35,
            echOnH2 = snap.dpiScore in 20..60,
            keepaliveSec = if (snap.cellular) 20 else 30,
            reconnect = true,
            dataCheck = true,
        )

        val extras = AetherSmartPolicy.toEngineMap(hints).toMutableMap()
        extras["aether_dns_order"] = dnsOrder
        extras["aether_sni_auto"] = sni
        extras["aether_anti_dpi_mode"] = mode.id
        extras["aether_anti_dpi_title"] = mode.titleFa
        extras["aether_protocol_selection"] = protocolSelection.name
        extras["aether_network_cellular"] = snap.cellular
        extras["aether_network_operator"] = snap.operator.orEmpty()
        extras["aether_dpi_score"] = snap.dpiScore
        if (dual != null) {
            extras["aether_strategy"] = AetherAntiDpiStrategy.DUAL_PATH_BALLISTIC
            extras["aether_bullet_modes"] = dual.bulletModes.map { it.id }
            extras["aether_mortar_modes"] = dual.mortarBoostModes.map { it.id }
            extras["aether_warhead_modes"] = dual.warheadModes.map { it.id }
            extras["aether_race_paths"] = dual.raceBoth
        }
        return hints to extras
    }
}
