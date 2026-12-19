# GHOST MOD — فهرست کامل (v2.2) · شاخه اتر-هوشمند

## هسته ضد DPI
- Long-press ۲ث → Smart Settings Bento
- دستی / خودکار + شدت
- Fragment, uTLS, Reality, Vision, Wrapping, Junk, Double-hop
- Iranian Morphing + Wormhole + Ephemeral
- اعمال روی همه تونل‌ها در Connect

## Decoy
- CDN / whitelist-style path (address + server_name + auto)
- Iranian Apps: روبیکا، دیجیکالا، نشان، ترب، شاد، اسنپ، دیوار، …
- Hybrid + decoy traffic

## عملکرد کرنل / صف (جدید v2.2)
### Zero-Copy
- L0 Off · L1 Userspace lean · L2 Socket hint (MSG_ZEROCOPY در صورت پشتیبانی) · L3 Kernel (روت/دسکتاپ)
- auto + fallback اجباری روی اندروید غیروت

### FQ-CoDel و Queue
- userspace CoDel-like روی تونل
- kernel qdisc فقط با دسترسی
- target/interval/flows قابل تنظیم

### TCP · UDP · Buffering
- بافر send/recv (auto یا دستی)
- TCP_NODELAY / fast open hint
- UDP batch I/O + GSO/GRO hint
- max_backlog_ms + drop_policy: fifo | fair | codel_like

## UI
گروه «عملکرد و صف» داخل کاشی GHOST + وضعیت زنده ZC/Queue

## ServersScreen
Banner + فیلتر ضد DPI/Decoy + badge

## اسناد
- `07_DECOY_AND_IRANIAN_APPS.md`
- `08_KERNEL_ZEROCOPY_AND_QUEUE.md`
- `config/GHOST_MOD_CONFIG_SCHEMA.json` v2.2
