# GHOST MOD — ROOHVPN

GHOST MOD is a shared session policy and a set of **limited, per-core configuration adapters**. It is not a universal packet-manipulation engine.

## What is actually applied

| Core | Supported configuration path |
|---|---|
| Xray / SNI Spoof | Xray Fragment outbound and supported TLS fingerprint settings |
| sing-box | TLS fragmentation, record fragmentation and uTLS on compatible TLS outbounds; not QUIC/Naive |
| Aether | MASQUE uTLS using CLI-supported fingerprints; fragmentation only when MASQUE is configured for HTTP/2 |
| Cross-chain | The adapter for each compatible member is applied while building that member's configuration |
| OpenConnect, Psiphon, Tor, SSH, DNS Tunnel, MasterDNS | Explicit lifecycle-only adapter object; preserves the original profile and reports no core-level GHOST tuning |
| Android system IKEv2 | Not supported by the GHOST adapter path |

A setting is active only when its adapter is present and the selected protocol supports it. An option in the UI, config model, generic hint map, or native source folder is not proof of runtime execution.

## Automatic mode

Automatic mode may adjust the session's intensity hint using coarse Android transport and estimated bandwidth. It does not identify a DPI product, carrier filtering method, packet loss, or radio quality. It does not turn on Decoy, Morphing, Zero-Copy, UDP batching, or kernel queue features.

## Not implemented as a runtime capability

- Fake packets, TTL/sequence/checksum manipulation, and TCP desynchronization
- Decoy traffic, Iranian application morphing, Covert Channel, Wormhole, and ephemeral tunnels
- Kernel Zero-Copy, eBPF/netfilter hooks, and real FQ-CoDel queue discipline
- Global TCP_NODELAY or UDP batching across all native cores
- Confirmed DPI/traffic-shaping detection, ICMP ping, or IP-layer packet-loss measurement

GHOST ZX is a separate feature and must not be presented as GHOST MOD.

## Android source/build integration

The Android app adds the complete `ghost-mod/android/src/main/java` tree to its application source set in `app/build.gradle.kts`, so the Kotlin GHOST MOD runtime and GHOST ZX extension are compiled as app sources. The app also depends on `androidx.localbroadcastmanager:localbroadcastmanager` for the existing GHOST state hooks.

The pinned `zedcore-r12` AAR downloaded by `tools/get-cores.sh` provides the native Go engine bindings (Xray, sing-box, Psiphon, DNS tunnel and related packages); it does not supply these GHOST Kotlin classes. A new AAR release is not required merely to include the GHOST Kotlin source in the app. AAR republishing is still required for changes made inside the native Go engines themselves.

Source inclusion is not the same as a successful compile or verified runtime behavior. Android CI must pass, then every adapter still needs separate end-to-end testing on a real device.

## Verification required before release

1. Publish a matching zedcore AAR and pin its immutable release/checksum.
2. Run Android unit tests and assemble all supported APK ABIs.
3. Test each adapter on a real device with a separate app traffic probe.
4. Verify fallback, reconnect, battery and data consumption.
5. Show per-core adapter state in the app, not just the user's selected settings.

## Aether Smart telemetry limits

The diagnostics record probe wall time and the app process CPU-time delta while probes run. Android BatteryManager readings are device-wide capacity/current/charge-counter snapshots; the interval delta cannot attribute battery use to the Aether child process. Do not report either as Aether-only energy or CPU measurements.
