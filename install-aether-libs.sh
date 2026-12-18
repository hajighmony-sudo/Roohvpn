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
  git -C "$ROOT" submodule update --init --recursive aether
fi
if [[ ! -f "$ROOT/aether/aether/Cargo.toml" ]]; then
  echo "Aether submodule is missing. Run: git submodule update --init --recursive aether" >&2
  exit 1
fi

export NDK_HOME
bash "$ROOT/compile-aether.sh"
bash "$ROOT/compile-psiphon.sh"
bash "$ROOT/compile-pt.sh"

SOURCE="$ROOT/libs-aether"
DEST="$ROOT/app/src/main/jniLibs"
ABIS=(armeabi-v7a arm64-v8a x86_64)
for abi in "${ABIS[@]}"; do
  mkdir -p "$DEST/$abi"
  for name in libaether.so libpsiphon-tunnel-core.so liblyrebird.so; do
    case "$name" in
      libaether.so) source_dir="$ROOT/libs-aether" ;;
      libpsiphon-tunnel-core.so) source_dir="$ROOT/libs-psiphon" ;;
      liblyrebird.so) source_dir="$ROOT/libs-pt" ;;
    esac
    binary="$source_dir/$abi/$name"
    [[ -s "$binary" ]] || { echo "Missing $name for $abi: $binary" >&2; exit 1; }
    install -m 755 "$binary" "$DEST/$abi/$name"
  done
done

echo "Aether, its own Psiphon client, and Tor pluggable transport installed into app/src/main/jniLibs."
