<p align="center">
  <img src="docs/assets/icon.webp" width="240" alt="RØØH VPN app icon — silver RN monogram, security shield and orbital ring on a black background">
</p>

<h1 align="center">RØØH VPN</h1>

<p align="center">Every way through, in one app.</p>

<p align="center">
  <a href="https://github.com/hajighmony-sudo/Roohvpn/releases/latest"><img src="https://img.shields.io/github/v/release/hajighmony-sudo/Roohvpn?style=flat-square&color=C7F24E&labelColor=15170B&label=release" alt="Latest release"></a>
  <a href="https://github.com/hajighmony-sudo/Roohvpn/releases/latest"><img src="https://img.shields.io/badge/Downloads-GitHub%20Releases-C7F24E?style=flat-square&labelColor=15170B" alt="GitHub Releases"></a>
  <img src="https://img.shields.io/badge/Android%20%C2%B7%20Linux%20%C2%B7%20Windows%20%C2%B7%20macOS-C7F24E?style=flat-square&labelColor=15170B" alt="Android, Linux, Windows, macOS">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-C7F24E?style=flat-square&labelColor=15170B" alt="AGPL-3.0"></a>
</p>

<p align="center"><b>English</b> · <a href="README.fa.md">فارسی</a> · <a href="README.ja.md">日本語</a></p>

## What is ROOHVPN?

RØØH VPN (ROOHVPN) is a multi-engine VPN and proxy client for Android, Linux, Windows and macOS that ships with more than one
engine. When one route is blocked, the next one is already installed: Xray and sing-box for the
usual protocols, Psiphon and Tor for when nothing else connects, DNS tunnels for networks that let
little more than DNS through, and WireGuard, AmneziaWG, OpenConnect and IKEv2 for servers you
already run. Engines can be chained through each other, and one tap tests every server and moves
the connection to the fastest one.

<p align="center">
  <img src="docs/assets/showcase.png" width="100%" alt="ROOHVPN: home, servers and settings">
</p>

## Engines

| Engine | Carries |
|---|---|
| Xray | VLESS with Reality, Vision and XHTTP, VMess, Trojan, Shadowsocks, Hysteria2, WireGuard, AmneziaWG |
| sing-box | TUIC, Naive, AnyTLS, ShadowTLS, OpenVPN `.ovpn` files, and plain sing-box JSON |
| **Aether** (Android) | Independent native WARP core: WireGuard, MASQUE (HTTP/3 or HTTP/2), GOOL, MIM and WireGuard-over-MASQUE; optional integrated Psiphon and Tor modes; endpoint scanning and `aether://` profiles |
| Psiphon | Psiphon's own network; no server of yours needed |
| Tor | obfs4, Snowflake and Conjure bridges |
| DNS tunnels | DNSTT, VayDNS and MasterDNS, over UDP, TCP, DoT or DoH |
| OpenConnect | Cisco AnyConnect and compatible gateways |
| IKEv2 | the IPsec client built into Android |
| SSH | on its own, or through any of the above |

**Android** includes Aether and the full engine set listed above. Linux, Windows and macOS carry Xray, sing-box, the DNS tunnels and SSH; Aether is currently Android-only.

## Features

- Imports share links, subscriptions, Xray and sing-box JSON, `.ovpn`, Amnezia `vpn://` and QR codes
- Auto-select tests available servers, prefers the fastest reachable option and can fail over when a route stops working
- **Aether Smart (Android):** evaluates coarse network properties exposed by Android (Wi-Fi/cellular/Ethernet, metered state and reported link bandwidth) and prepares an Aether profile with suggested protocol, transport, scan mode and optional Psiphon/Tor path
- Aether profiles support independent settings, endpoint scanning and `aether://` share-link parsing/generation where implemented in this branch
- A launcher identity built around the silver RØØH monogram, shield and orbital ring; Android adaptive-icon resources include a monochrome layer for supported themed-icon launchers
- Chains in both directions, for example Xray over Tor or Tor over Xray
- Per-app routing, a geoip/geosite rule editor, and SNI spoofing on rooted devices
- Vault: share a config as a `.zsx` file that connects without showing it, with an optional password and expiry date
- Speed test, MTU finder, DNS resolver scanner and a live log
- Material 3 Expressive, light and dark, in English, Persian, Russian and Chinese

### Aether Smart and privacy

Aether Smart is a network-aware profile assistant, not a promise that every network will connect. It uses Android network capability information available to the app to choose a starting configuration. It does **not** read a phone number, IMSI, SIM serial, contacts, precise location or carrier-account credentials. The selected endpoint is left for the scanner to discover and validate. Actual reachability depends on the network, endpoint availability and the selected engine.

### App icon and Android theming

The RØØH VPN mark combines a silver **RN** monogram, a protective shield, a lock and an orbital ring. The launcher uses Android adaptive-icon layers so compatible launchers can apply their own icon mask. A monochrome layer is provided for supported themed-icon modes (Android 13+); the final appearance and tint are controlled by the launcher and device theme, so Samsung One UI, Xiaomi HyperOS and other launchers may render the same source artwork slightly differently.

## Download

**Android:** get the APK for your device from [Releases](https://github.com/hajighmony-sudo/Roohvpn/releases/latest)
(`arm64-v8a` for almost every phone, `armeabi-v7a` for older ones, `x86` and `x86_64` for Intel tablets,
Chromebooks and emulators).

**Linux:** `.deb`, `.rpm`, `.AppImage` or `.tar.gz` for x86_64 or ARM64 from Releases. On Linux, build a package from source using the commands below.

**Windows:** the `.msi` installer, or the portable `.zip`, for x64 or ARM64.

**macOS:** the `.dmg` for Apple Silicon or for Intel. The app is not notarized, so open it the
first time with right-click, then Open.

## Building

```sh
./tools/get-cores.sh android     # downloads the other engines and builds Aether + its Psiphon/Tor helpers
./gradlew :app:assembleRelease   # four APKs, one per ABI
./gradlew :desktop:packageDeb    # or packageRpm, packageMsi, packageDmg
```

The Android Aether build also needs a stable Rust toolchain, Go, CMake, libclang and the Android NDK.
The Aether, Psiphon and Lyrebird executables are built for arm64-v8a, armeabi-v7a and x86_64;
the x86 APK does not include Aether.

Every engine is built in a separate core-build repository, one workflow per engine, from the forks and exact commits in its `pins.txt`. [`tools/cores.txt`](tools/cores.txt)
names the build each release takes. Pushing a `v*` tag builds Android and every desktop system in CI
and puts them all in one release; Android and desktop share one version.

## Credits

The DNSTT and VayDNS modes of the DNS tunnel are built with the
[VayDNS](https://github.com/net2share/vaydns) library, a fork of [dnstt](https://www.bamsoftware.com/software/dnstt/). The MasterDNS mode is a separate engine, credited below.

The main ideas of the tunnel come from [SlipNet](https://github.com/anonvector/SlipNet) by anonvector: DNS over plain TCP (VayDNS does not have this by itself), the fan-out and round-robin resolver modes with spread count, the DNS pool that picks the fastest resolvers on each connect, the global resolver override and prevent-DNS-fallback settings, and the design and text of the DNS and SSH settings.

Versions before 3.0.9 used SlipNet's own engine, including its TCP transport, inside the core. Since 3.0.9, the engine is `zeddns`, written for this app. It has the same features, but with its own code.

ROOHVPN also stands on [Xray-core](https://github.com/XTLS/Xray-core), [sing-box](https://github.com/SagerNet/sing-box), [Psiphon](https://github.com/Psiphon-Labs/psiphon-tunnel-core), [Tor](https://www.torproject.org/), [MasterDnsVPN](https://github.com/masterking32/MasterDnsVPN), [AmneziaWG](https://github.com/amnezia-vpn/amneziawg-go), [OpenConnect](https://www.infradead.org/openconnect/), [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel), and [zeptun](https://github.com/Noisemux/zeptun). Their licences are in [NOTICE](NOTICE).

## License

[AGPL-3.0](LICENSE). The core also links sing-box, Psiphon and sing-openvpn, which are GPL-3.0;
section 13 of GPL-3.0 allows combining them with AGPL-3.0 code, and each keeps its own licence.
