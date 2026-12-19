# معماری لایه‌ای GHOST MOD v2.2

```
[UI] Long-press Settings → Smart Settings Bento → GHOST tile
        ↓
[Policy] GhostModManager (enabled, mode, intensity, manual.*)
        ↓
[Connect] GhostConnectInterceptor → ConnectionPlan
        ↓
[Engine] GhostEngineInterceptor → outbound extras
        ↓
[Path]  anti-DPI | Iranian decoy | CDN decoy | wormhole
        ↓
[Perf]  zero-copy level | FQ-CoDel | TCP/UDP buffers | backlog
        ↓
[Native] rust kernel/mod policy + optional C FFI
        ↓
[VpnService / Aether / Xray / sing-box]
```

هر لایه فقط قرارداد داده (JSON/Map) رد و بدل می‌کند؛ جزئیات بسته داخل موتور است.
