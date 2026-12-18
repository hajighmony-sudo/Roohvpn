# Aether Core - Stage 1 (Complete)

This branch now includes the **full Aether core** from PattNG / patterniha/Aether as a first-class engine, without modifying any existing engines (Xray, sing-box, Psiphon, Tor, DNS tunnels, OpenConnect, IKEv2, SSH, etc.).

## What was added in Stage 1

- `.gitmodules` → submodule `aether` pointing to `https://github.com/patterniha/Aether.git`
- `compile-aether.sh` → exact build script used by PattNG (builds `libaether.so` for `armeabi-v7a`, `arm64-v8a`, `x86_64` with Tor feature enabled)
- This documentation

## How to initialize and build the core

```bash
# 1. Clone / pull the branch
git checkout اتر-هوشمند
git pull

# 2. Initialize the Aether submodule
git submodule update --init --recursive

# 3. Set Android NDK
export NDK_HOME=/path/to/android-ndk-r26b   # or newer

# 4. Build
chmod +x compile-aether.sh
./compile-aether.sh
```

After successful build you will have:

```
libs-aether/
  armeabi-v7a/libaether.so
  arm64-v8a/libaether.so
  x86_64/libaether.so
```

## Place the libraries into the app

```bash
mkdir -p app/src/main/jniLibs/{armeabi-v7a,arm64-v8a,x86_64}
cp libs-aether/armeabi-v7a/libaether.so app/src/main/jniLibs/armeabi-v7a/
cp libs-aether/arm64-v8a/libaether.so   app/src/main/jniLibs/arm64-v8a/
cp libs-aether/x86_64/libaether.so      app/src/main/jniLibs/x86_64/
```

> Note: Full Aether features (Psiphon + Tor inside/around the tunnel) also need the Psiphon client and Tor pluggable transport (lyrebird) binaries placed next to `libaether.so`. These will be handled in later stages when the Java/Kotlin integration layer is added.

## What comes next (Stage 2+)

- Kotlin/Java management classes (`AetherCore`, `AetherCoreManager`, `AetherScanner`, `AetherIdentityManager`, ...)
- Profile type + `aether://` link support
- Full Aether Editor UI (protocol, scan endpoint, WARP key, Psiphon/Tor options, fragmentation, ECH, ...)
- Integration as a new Engine in the multi-core system
- Mention / tagging in server list (like PattNG)

## Important

- No existing engine, routing, UI, or core was modified in Stage 1.
- Aether runs as its own process (child process + SOCKS hop), exactly as in PattNG and ArasClient.
- The binary is large (~50+ MB per ABI) because it embeds the necessary components for WARP + MASQUE + Tor + Psiphon support.

---

**Stage 1 status: COMPLETE**
