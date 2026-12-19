# Build GHOST core

```bash
cd ghost-mod/native/rust
cargo ndk -t arm64-v8a -t armeabi-v7a -o ../../android/src/main/jniLibs build --release
```
