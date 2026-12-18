# Aether Stage 1 – Core Build Infrastructure

This branch already contained the Aether submodule declaration and `compile-aether.sh`.

Stage 1 is now completed with the companion build scripts required for **full Aether capabilities**:

- `compile-aether.sh` – builds `libaether.so` (WARP / MASQUE / gool / mim + Tor feature)
- `compile-psiphon.sh` – builds `libpsiphon-tunnel-core.so` (Psiphon client used by Aether)
- `compile-pt.sh` – builds `liblyrebird.so` (Tor pluggable transport: obfs4, snowflake, webtunnel, meek)

## How to build the cores (local)

```bash
# 1. Init the submodule
git submodule update --init --recursive

# 2. Build Aether core (needs Android NDK + Rust)
export NDK_HOME=/path/to/android-ndk
./compile-aether.sh

# 3. Build Psiphon client (needs Go)
./compile-psiphon.sh

# 4. Build Tor PT / lyrebird (needs Go)
./compile-pt.sh
```

Output directories:
- `libs-aether/<abi>/libaether.so`
- `libs-psiphon/<abi>/libpsiphon-tunnel-core.so`
- `libs-pt/<abi>/liblyrebird.so`

Supported ABIs: `armeabi-v7a`, `arm64-v8a`, `x86_64`

## Next stages (not done yet)

- Stage 2: AetherCoreManager + scanner + identity classes (Kotlin)
- Stage 3: Aether profile type + aether:// link support
- Stage 4: Aether editor UI
- Stage 5: Engine registration inside the multi-core system (without touching existing engines)

No existing ZedSecure engines, UI, routing or other features were modified in this commit.
