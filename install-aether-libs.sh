#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
NDK_HOME="${NDK_HOME:-${ANDROID_NDK_HOME:-}}"
if [[ -z "$NDK_HOME" || ! -d "$NDK_HOME" ]]; then
  echo "Set NDK_HOME (or ANDROID_NDK_HOME) to a valid Android NDK directory." >&2
  exit 1
fi
if ! command -v cargo >/dev/null 2>&1; then
  echo "Rust/Cargo is required. Install the stable Rust toolchain first." >&2
  exit 1
fi
if [[ ! -f "$ROOT/aether/aether/Cargo.toml" ]]; then
  echo "Aether submodule is missing. Run: git submodule update --init --recursive" >&2
  exit 1
fi

export NDK_HOME
"$ROOT/compile-aether.sh"

SOURCE="$ROOT/libs-aether"
DEST="$ROOT/app/src/main/jniLibs"
ABIS=(armeabi-v7a arm64-v8a x86_64)
for abi in "${ABIS[@]}"; do
  binary="$SOURCE/$abi/libaether.so"
  [[ -s "$binary" ]] || { echo "Missing Aether binary for $abi: $binary" >&2; exit 1; }
  mkdir -p "$DEST/$abi"
  install -m 755 "$binary" "$DEST/$abi/libaether.so"
done

echo "Aether native core installed into app/src/main/jniLibs."
echo "Psiphon and Lyrebird helper binaries are separate runtime dependencies and are not fabricated by this script."
