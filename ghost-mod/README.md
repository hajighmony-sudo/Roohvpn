# GHOST MOD — ROOHVPN

GHOST MOD is a shared session policy and a set of **limited, per-core configuration adapters**. It is not a universal packet-manipulation engine.

## What is actually applied

| Core | Supported configuration path |
|---|---|
| Xray / SNI Spoof | Xray Fragment outbound and supported TLS fingerprint settings |
| sing-box | TLS fragmentation, record fragmentation and uTLS on compatible TLS outbounds; not QUIC/Naive |
| Aether | MASQUE uTLS; fragmentation only when MASQUE is configured for HTTP/2 |
| Cross-chain | The adapter for each compatible member is applied while building that member's configuration |
| OpenConnect, Psiphon, Tor, SSH, DNS Tunnel, MasterDNS | Session lifecycle only; no GHOST-specific engine adapter |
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

## Android build integration boundary

The Android app consumes app/libs/zedcore.aar. tools/get-cores.sh downloads that AAR from the pinned zedcore release in tools/cores.txt (currently zedcore-r12). The app Gradle file adds the GHOST ZX source folder, but does not add the complete ghost-mod/android/src/main/java tree as an app source set.

Therefore, updates to GHOST MOD Kotlin sources in this repository are source-side changes until the matching implementation is built and published in a new zedcore AAR release, and the pin in tools/cores.txt is updated. Do not treat those source edits as included in an APK while the app still fetches the old AAR.

## Verification required before release

1. Publish a matching zedcore AAR and pin its immutable release/checksum.
2. Run Android unit tests and assemble all supported APK ABIs.
3. Test each adapter on a real device with a separate app traffic probe.
4. Verify fallback, reconnect, battery and data consumption.
5. Show per-core adapter state in the app, not just the user's selected settings.
