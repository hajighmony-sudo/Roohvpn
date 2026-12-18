# Aether upstream integration

This branch pins the Aether Rust engine used by PattNG as a Git submodule:

- Upstream app: https://github.com/patterniha/PattNG
- Upstream native engine: https://github.com/patterniha/Aether
- Pinned native engine revision: `3834cfa5d74a01fee14f8bbd1c301f1663073e30`
- Upstream app branch inspected: `my-releases`

## Native build

Initialize the pinned engine and build the Android executable:

```bash
git submodule update --init --recursive
export NDK_HOME="$ANDROID_HOME/ndk/<installed-version>"
./compile-aether.sh
./install-aether-libs.sh
```

The installer stages `libaether.so` for the ABIs built by the upstream release script: armeabi-v7a, arm64-v8a and x86_64. The app's Gradle Android source set packages JNI libraries from `app/src/main/jniLibs`.

## Important integration boundary

The native Aether engine is pinned here; the presence of the engine does not by itself make every PattNG application feature available in ZedSecure. PattNG's Kotlin layer contains app-specific profile serialization, WARP identity/key storage, scanner and delay tester, advanced editor, Tor/Psiphon configuration, proxy-chain dependency resolution and lifecycle management. Those APIs depend on PattNG's V2Ray profile model and service, and must be ported to ZedSecure's `VpnProfile`, `ConfigRepository`, `StartPlanner` and `ZedVpnService` before claiming feature parity.

This commit deliberately does not copy incompatible PattNG packages into the ZedSecure app or claim that an APK has been built. The existing Aether UI/profile/controller scaffolding remains in place; the pinned engine and reproducible native packaging step are added here as the foundation for the remaining integration.

## Licensing and attribution

PattNG's repository is GPL-3.0. Keep its license and upstream notices with redistributed derived code. The Aether engine is maintained separately; consult the license and notices in the pinned Aether submodule before distributing binaries or derived source.
