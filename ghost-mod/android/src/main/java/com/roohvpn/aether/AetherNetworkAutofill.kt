package com.roohvpn.aether

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.roohvpn.aether.AetherSmartPolicy.IpVersion
import com.roohvpn.aether.AetherSmartPolicy.MasqueTransport
import com.roohvpn.aether.AetherSmartPolicy.Protocol
import com.roohvpn.aether.AetherSmartPolicy.ProfileHints
import com.roohvpn.aether.AetherSmartPolicy.SniMode

/**
 * Legacy, coarse network autofill helper.
 *
 * It deliberately does not inspect SIM/operator identity, MCC/MNC, roaming,
 * local IP addresses or location. Cellular transport does not imply a country.
 * Network anomaly scores are not DPI measurements and are not used to select
 * decoys, dial modes, underlays or anti-filter strategies.
 *
 * Production Aether Smart profile creation is handled by AetherSmartAdvisor
 * and StartPlanner; this class only provides a conservative compatibility map.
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
        /** Kept nullable for source compatibility; never populated by this helper. */
        val operator: String? = null,
        /** Kept nullable for source compatibility; never populated by this helper. */
        val mccMnc: String? = null,
        val roaming: Boolean = false,
        val hasIpv4: Boolean,
        val hasIpv6: Boolean,
        val validated: Boolean,
        /** Country is never inferred from transport type. */
        val preferIran: Boolean = false,
        /** Legacy field only; not interpreted as DPI evidence. */
        val dpiScore: Int = 0,
    )

    fun snapshot(context: Context, dpiScore: Int = 0): NetworkSnapshot {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = manager?.activeNetwork
        val capabilities = network?.let { manager.getNetworkCapabilities(it) }
        val linkProperties = network?.let { manager.getLinkProperties(it) }
        val addresses = linkProperties?.linkAddresses.orEmpty().map { it.address }

        return NetworkSnapshot(
            cellular = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
            wifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
            downstreamKbps = capabilities?.linkDownstreamBandwidthKbps?.coerceAtLeast(0) ?: 0,
            upstreamKbps = capabilities?.linkUpstreamBandwidthKbps?.coerceAtLeast(0) ?: 0,
            operator = null,
            mccMnc = null,
            roaming = false,
            hasIpv4 = addresses.any { it is java.net.Inet4Address },
            hasIpv6 = addresses.any { it !is java.net.Inet4Address },
            validated = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            preferIran = false,
            dpiScore = dpiScore,
        )
    }

    fun autoProtocol(snapshot: NetworkSnapshot): Protocol = when {
        snapshot.wifi && snapshot.downstreamKbps in 1 until 3_000 -> Protocol.MASQUE
        snapshot.downstreamKbps >= 20_000 && snapshot.validated -> Protocol.WG
        else -> Protocol.MASQUE
    }

    fun build(
        context: Context,
        protocolSelection: ProtocolSelection = ProtocolSelection.AUTO,
        dpiScore: Int = 0,
        useDualPath: Boolean = false,
    ): Pair<ProfileHints, Map<String, Any>> {
        val snapshot = snapshot(context, dpiScore)
        val protocol = when (protocolSelection) {
            ProtocolSelection.AUTO -> autoProtocol(snapshot)
            ProtocolSelection.WG -> Protocol.WG
            ProtocolSelection.MASQUE -> Protocol.MASQUE
            ProtocolSelection.GOOL -> Protocol.GOOL
            ProtocolSelection.MIM -> Protocol.MIM
            ProtocolSelection.WIW -> Protocol.WIW
        }

        val ipVersion = when {
            snapshot.hasIpv4 && snapshot.hasIpv6 -> IpVersion.DUAL
            snapshot.hasIpv6 -> IpVersion.V6
            else -> IpVersion.V4
        }

        val hints = ProfileHints(
            protocol = protocol,
            masqueTransport = MasqueTransport.AUTO,
            ipVersion = ipVersion,
            sniMode = SniMode.DEFAULT,
            sniManual = "",
            scanOnEmptyEndpoint = true,
            preferLastGoodEndpoint = true,
            fragmentation = false,
            echOnH2 = false,
            keepaliveSec = if (snapshot.cellular) 20 else 30,
            reconnect = true,
            dataCheck = true,
        )

        val extras = AetherSmartPolicy.toEngineMap(hints).toMutableMap()
        extras["aether_protocol_selection"] = protocolSelection.name
        extras["aether_network_cellular"] = snapshot.cellular
        extras["aether_network_wifi"] = snapshot.wifi
        extras["aether_network_validated"] = snapshot.validated
        extras["aether_network_downstream_kbps"] = snapshot.downstreamKbps
        extras["aether_network_upstream_kbps"] = snapshot.upstreamKbps
        extras["aether_network_has_ipv4"] = snapshot.hasIpv4
        extras["aether_network_has_ipv6"] = snapshot.hasIpv6
        extras["aether_auto_country_inference"] = false
        extras["aether_dual_path_enabled"] = false

        return hints to extras
    }
}
