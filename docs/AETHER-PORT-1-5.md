# Aether Android port: items 1–5

This branch carries the Aether runtime as a separate Android engine. It does not delegate to the app's standalone Psiphon or Tor controllers.

## Runtime and native dependencies

The pinned `aether` submodule builds the Rust Aether CLI with its `tor` feature enabled. Android core setup builds and stages:

- `libaether.so` — executable Rust Aether core (despite the Android native-library suffix).
- `libpsiphon-tunnel-core.so` — Aether's own Psiphon child executable.
- `liblyrebird.so` — Aether Arti's pluggable-transport helper.

The binaries are built for `arm64-v8a`, `armeabi-v7a` and `x86_64`. The app's `x86` ABI remains buildable but has no Aether runtime.

Run `./tools/get-cores.sh android` before the Gradle build. The host needs a stable Rust toolchain, Go 1.25, Android NDK 27.2.12479018, CMake, Ninja and libclang. The Android release and bundle workflows check that all three Aether binaries are present for each supported ABI.

## Aether-owned WARP identities

`AetherIdentityManager` stores identity files under the app-private `files/aether` directory. It supports the native registration kinds `wg`, `masque`, `gool-classic`, `mim`, `gool` and `all`. New identities are staged in a renewal directory and replace the active set only after every requested file validates. Recovery finishes an interrupted, already-marked rotation before a core reads the files.

The classic GOOL and WireGuard-over-MASQUE modes are intentionally distinct:

- Classic GOOL uses two WireGuard identities.
- MIM uses two MASQUE identities.
- WireGuard-over-MASQUE uses a MASQUE identity plus its own inner WireGuard identity.

Private keys stay in the native identity files and are not serialized into Aether share links.

## Aether-internal Psiphon and Tor

The Aether process receives its own Psiphon executable through `AETHER_PSIPHON_BIN`, and its own Lyrebird transport mappings through `AETHER_TOR_PT`. The Rust core contains Arti through the `tor` feature. Session state and probe state use separate Psiphon and Tor directories; scans, registrations and temporary-core probes are serialized so they do not contend for a shared Psiphon datastore.

These paths do not call the app's standalone `PsiphonController` or `TorController`.

## Scanning and route measurement

`AetherScanner` parses the native endpoint reports for WireGuard, MASQUE, classic GOOL, MIM and WireGuard-over-MASQUE. It preserves a selected MASQUE SNI and only accepts a named endpoint after an exit-country rule accepts it. WireGuard-over-MASQUE scanning selects the outer MASQUE gateway and retains the profile's inner WireGuard peer.

`AetherDelayTester` runs an isolated temporary Aether process and measures a real HTTPS request through its SOCKS listener. Startup time is excluded from the reported network round trip. `AetherRouteSelector` ranks candidate routes by that data-plane measurement.

## Verification

The unit tests live in `app/src/test/java/dev/cluvex/zedsecure/core/aether/AetherPortTest.kt`. Both Android build workflows run `./gradlew --no-daemon :app:testDebugUnitTest` before packaging.

The workflows are manually dispatched. A successful APK/AAB build and a physical-device run are not claimed by this port change alone. The Android VPN service/profile dispatch and user-facing editor are a separate integration layer beyond these five runtime components.
