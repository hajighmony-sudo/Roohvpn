# ساخت هسته GHOST MOD (Rust + C + Kotlin)

```bash
cd ghost-mod/native/rust
cargo ndk -t arm64-v8a -t armeabi-v7a -o ../../android/src/main/jniLibs build --release
```

Kotlin facade: `com.roohvpn.ghost.GhostModEngine` + `GhostNative` JNI.
