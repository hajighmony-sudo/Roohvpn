package dev.cluvex.zedsecure.core

import com.roohvpn.ghost.GhostModConfig
import dev.cluvex.zedsecure.domain.config.SingBoxTuning
import dev.cluvex.zedsecure.domain.config.XrayJsonBuilder

/** Real Xray JSON policy adapter. Only settings supported by the Xray builder are changed. */
object XrayGhostAdapter {
    fun apply(options: XrayJsonBuilder.BuildOptions, ghost: GhostModConfig): XrayJsonBuilder.BuildOptions {
        if (!ghost.enabled) return options
        return options.copy(
            fragmentEnabled = options.fragmentEnabled || ghost.manual.fragmentation,
            ghostFingerprint = if (ghost.manual.utlsMimicry) {
                ghost.manual.utlsFingerprint
            } else {
                options.ghostFingerprint
            },
        )
    }
}

/**
 * Real sing-box tuning adapter. The override flag is important: an explicit imported false
 * must not silently suppress an enabled GHOST TLS setting. The tuning helper still filters
 * unsupported QUIC and Naive fields by outbound type.
 */
object SingBoxGhostAdapter {
    fun apply(base: SingBoxTuning, ghost: GhostModConfig): SingBoxTuning {
        if (!ghost.enabled) return base
        return base.copy(
            tlsFragment = base.tlsFragment || ghost.manual.fragmentation,
            tlsRecordFragment = base.tlsRecordFragment || ghost.manual.fragmentation,
            utlsFingerprint = if (ghost.manual.utlsMimicry) {
                ghost.manual.utlsFingerprint
            } else {
                base.utlsFingerprint
            },
            overrideTlsOptions = base.overrideTlsOptions || ghost.manual.fragmentation || ghost.manual.utlsMimicry,
        )
    }
}

/**
 * These engines have explicit GHOST adapter objects so their unsupported boundary is testable.
 * Until the engine exposes a supported configuration hook, apply() intentionally preserves the
 * original profile byte-for-byte/value-for-value; it never injects generic hints into the core.
 */
interface LifecycleOnlyGhostAdapter {
    val coreKind: String
    fun <T> apply(profile: T): T = profile
    fun report(): GhostCoreAdapterCatalog.Report = GhostCoreAdapterCatalog.forKind(coreKind)
}

object OpenConnectGhostAdapter : LifecycleOnlyGhostAdapter {
    override val coreKind = "openconnect"
}

object PsiphonGhostAdapter : LifecycleOnlyGhostAdapter {
    override val coreKind = "psiphon"
}

object TorGhostAdapter : LifecycleOnlyGhostAdapter {
    override val coreKind = "tor"
}

object SshGhostAdapter : LifecycleOnlyGhostAdapter {
    override val coreKind = "ssh"
}

object DnsTunnelGhostAdapter : LifecycleOnlyGhostAdapter {
    override val coreKind = "dns-tunnel"
}

object MasterDnsGhostAdapter : LifecycleOnlyGhostAdapter {
    override val coreKind = "masterdns"
}

object SystemIkev2GhostAdapter : LifecycleOnlyGhostAdapter {
    override val coreKind = "ikev2"
}

/** Cross-chain does not inject shared flags; each member is passed to its own adapter. */
object CrossChainGhostAdapter {
    fun report(): GhostCoreAdapterCatalog.Report = GhostCoreAdapterCatalog.forKind("cross-chain")

    /**
     * Builds each member independently. The callback dispatches to that member's native adapter;
     * no shared GHOST flags are injected into the chain wrapper itself.
     */
    fun <T> applyMembers(
        inner: T,
        outer: T,
        buildMember: (profile: T, isCarrier: Boolean) -> String,
    ): Pair<String, String> = buildMember(inner, false) to buildMember(outer, true)
}
