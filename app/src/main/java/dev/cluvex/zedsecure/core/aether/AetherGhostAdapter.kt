package dev.cluvex.zedsecure.core.aether

import com.roohvpn.ghost.GhostModConfig

/**
 * Applies only GHOST options that the Aether CLI actually exposes.
 *
 * Aether currently accepts a TLS fingerprint on MASQUE paths and packet fragmentation
 * only for MASQUE over HTTP/2. WireGuard-only paths do not receive these options.
 */
object AetherGhostAdapter {
    fun apply(profile: AetherProfile, ghost: GhostModConfig): AetherProfile {
        if (!ghost.enabled || !profile.protocol.overMasque) return profile

        val manual = ghost.manual
        val wantsFragmentation = profile.fragment || manual.fragmentation
        val transport = if (wantsFragmentation) AetherTransport.HTTP2 else profile.transport

        return profile.copy(
            transport = transport,
            fragment = wantsFragmentation && transport == AetherTransport.HTTP2,
            // Do not pretend a preset is active when this Aether CLI build has no matching arguments.
            tlsFingerprint = if (manual.utlsMimicry && AetherTlsFingerprint.supports(manual.utlsFingerprint)) {
                manual.utlsFingerprint
            } else {
                profile.tlsFingerprint
            },
        )
    }
}
