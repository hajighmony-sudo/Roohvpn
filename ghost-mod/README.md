# GHOST MOD — کامل (v2.2) · شاخه اتر-هوشمند

موتور سیاست سراسری ضد DPI + Decoy + عملکرد برای **Roohvpn / RØH VPN**.

## نقطه ورود UI
- **۲ ثانیه** نگه‌داشتن دکمه سبز «تنظیمات» → صفحه تنظیمات هوشمند (Bento)
- کاشی **GHOST MOD**: روشن/خاموش، دستی/خودکار، شدت، Decoy، صف و Zero-Copy

## با Connect چه می‌شود؟
`GhostConnectInterceptor` قبل از اتصال اجرا می‌شود و روی **همه تونل‌ها و ترافیک session** اثر می‌گذارد.

## لایه‌ها
| لایه | محتوا |
|------|--------|
| Anti-DPI | Fragment, uTLS, Reality, Vision, Wrapping, Junk, Double-hop |
| Iranian | Morphing + Decoy اپ‌ها (روبیکا، دیجیکالا، نشان، …) |
| CDN Decoy | مسیر address/server_name سبک whitelist |
| Wormhole | Covert channel + ephemeral tunnels |
| Zero-Copy | lean → socket_hint → kernel (با fallback) |
| Queue | FQ-CoDel userspace/kernel, TCP/UDP buffer, backlog |

## ساختار پوشه
```
ghost-mod/
  README.md                 ← این فایل
  docs/                     ← مشخصات کامل 00…08 + ZX + COMPLETE
  config/GHOST_MOD_CONFIG_SCHEMA.json
  android/.../ghost/        ← Kotlin Manager, Connect, Config, Engine, UI, ZX
  native/rust + c           ← kernel/queue policy + FFI
  ui/                       ← long-press, bento, icons
  architecture/
```

## اسناد کلیدی
- `docs/06_FULL_UI_DESIGN_AND_AUTO_LOGIC.md`
- `docs/07_DECOY_AND_IRANIAN_APPS.md`
- `docs/08_KERNEL_ZEROCOPY_AND_QUEUE.md`
- `docs/COMPLETE_CHAT_FEATURES.md`
- `docs/FINAL_CHECKLIST.md`

## آیکون‌ها
سپر سه‌رنگ · طیف نئون · مخملی نارنجی · روح آبی · سایه سرخ

## ServersScreen
`ServersScreenGhostExtras.kt` — بنر GHOST، فیلتر Decoy/DPI-ready، EmptyState
