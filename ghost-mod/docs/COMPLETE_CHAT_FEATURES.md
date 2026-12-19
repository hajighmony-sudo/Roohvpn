# تکمیل نهایی — GHOST همه هسته‌ها + اتر

## اصل
GHOST MOD برای **تمام هسته‌ها** است: Xray، SNI Spoof، sing-box، Aether/Smart، Cross-chain، WG، OpenConnect، Psiphon، Tor، SSH، DNS، …
هر هسته آداپتور خودش را دارد (CONFIGURED / CONDITIONAL / LIFECYCLE_ONLY / DELEGATED / NOT_SUPPORTED).

## اتر تکمیل‌شده در لایه GHOST
- پل `AetherGhostBridge` (fingerprint، MASQUE H2، underlay bias، Smart meta)
- ادغام با Advisor/Scanner/Underlay از نظر ترتیب نشست
- مرزهای صادقانه آزمون و حریم خصوصی Smart

## اسناد
- `09_GHOST_ALL_CORES_AND_AETHER_COMPLETE.md`
- `GHOST_ALL_CORES_STATUS.md` (وضعیت اجرای واقعی)
- `08_KERNEL_ZEROCOPY_AND_QUEUE.md`
- `07_DECOY_AND_IRANIAN_APPS.md`

## کد
- `core/GhostMultiCoreBridge.kt`
- `core/AetherGhostBridge.kt`
- Manager / ConnectInterceptor / EngineInterceptor / VpnHooks
