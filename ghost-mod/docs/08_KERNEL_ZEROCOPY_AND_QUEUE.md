# GHOST MOD — Zero-Copy و مدیریت صف/بافر (FQ-CoDel · TCP · UDP)

**نسخه لایه:** 2.2  
**شاخه:** اتر-هوشمند

این سند لایهٔ **عملکرد و صف‌بندی** را به GHOST اضافه می‌کند تا در کنار Decoy و anti-DPI، ترافیک پایدارتر و کم‌تأخیرتر مدیریت شود.

---

## ۱. Zero-Copy روی اندروید

### هدف
کاهش کپی بافر بین userspace و کرنل در مسیر تونل (TUN ↔ سوکت outbound) برای:
- CPU کمتر
- تأخیر کمتر
- باتری بهتر در شدت‌های متوسط/بالای GHOST

### سطوح پشتیبانی (واقع‌بینانه)

| سطح | نیازمندی | اندروید | توضیح |
|-----|----------|--------|--------|
| **L0 Off** | هیچ | همه | مسیر عادی read/write |
| **L1 Userspace lean** | VpnService | بدون روت | بافرهای بزرگ‌تر، recvmmsg/sendmmsg در صورت API، کاهش alloc |
| **L2 Socket zero-copy hints** | API 24+ / هسته جدید | بدون روت محدود | `MSG_ZEROCOPY` روی UDP/TCP در صورت پشتیبانی دستگاه؛ fallback خودکار |
| **L3 Kernel assist** | root / magisk / desktop Linux | روت | splice/tee بین fdها، یا ماژول/اسکریپت صف |

> روی اکثر گوشی‌های غیروت، GHOST روی **L1** و در صورت امکان **L2** می‌ماند. L3 فقط وقتی `kernel_assist` واقعاً در دسترس باشد.

### پارامترهای GHOST
```json
"zero_copy": {
  "enabled": true,
  "level": "auto",          // off | lean | socket_hint | kernel
  "prefer_udp_paths": true,
  "fallback_on_error": true
}
```

### رفتار با شدت
- **کم:** lean (L1)
- **متوسط:** lean + socket_hint در صورت پشتیبانی
- **زیاد:** تلاش برای بالاترین سطح موجود + fallback

---

## ۲. FQ-CoDel و مدیریت صف

### FQ-CoDel چیست (خلاصه محصولی)
**Fair Queuing + Controlled Delay**: صف منصفانه بین جریان‌ها + کنترل تأخیر برای جلوگیری از bufferbloat.

در GHOST به‌عنوان **سیاست صف** استفاده می‌شود:
- روی لینوکس دسکتاپ / روت: امکان اعمال qdisc در صورت دسترسی
- روی اندروید غیروت: **شبیه‌سازی userspace** (fair scheduling بین جریان‌های تونل + محدودسازی صف داخلی VpnService/موتور)

### پارامترها
```json
"queue": {
  "fq_codel": {
    "enabled": true,
    "mode": "auto",           // off | userspace | kernel_qdisc
    "target_ms": 5,
    "interval_ms": 100,
    "flows": 1024,
    "quantum": 1514
  },
  "tcp": {
    "send_buffer_kb": 0,      // 0 = auto
    "recv_buffer_kb": 0,
    "congestion": "auto",     // auto | cubic | bbr (kernel/root only when available)
    "nodelay": true,
    "fast_open": "auto"
  },
  "udp": {
    "send_buffer_kb": 0,
    "recv_buffer_kb": 0,
    "gso_gro_hint": true,
    "batch_io": true
  },
  "buffering": {
    "tunnel_queue_packets": 0, // 0 = auto by intensity
    "max_backlog_ms": 50,
    "drop_policy": "codel_like" // fifo | codel_like | fair
  }
}
```

### نگاشت شدت → صف

| شدت | tunnel_queue | drop_policy | fq_codel mode |
|-----|--------------|-------------|--------------|
| کم | کوچک | fair | userspace سبک |
| متوسط | متوسط | codel_like | userspace |
| زیاد | کنترل‌شده (نه بی‌نهایت) | codel_like | userspace یا kernel_qdisc |

ایده: در فیلترینگ شدید، صف بی‌نهایت فقط latency را خراب می‌کند؛ GHOST صف را **کوتاه و منصفانه** نگه می‌دارد.

---

## ۳. TCP · UDP · Buffering در یک نگاه

| حوزه | کار GHOST |
|------|-----------|
| **TCP** | تنظیم بافر ارسال/دریافت، TCP_NODELAY، در صورت دسترسی congestion hint |
| **UDP** | بافر بزرگ‌تر برای Hysteria/QUIC/masque، batch I/O، GSO/GRO hint |
| **Buffering** | سقف backlog تونل بر حسب ms، سیاست drop شبیه CoDel |
| **Queue** | FQ بین جریان‌ها تا یک دانلود، بقیهٔ ترافیک را خفه نکند |

---

## ۴. ارتباط با بقیهٔ GHOST

```
Connect
  → GhostConnectInterceptor
  → ConnectionPlan {
       anti_dpi, decoy, iranian_apps,
       zero_copy.level,
       queue.fq_codel / tcp / udp / buffering
     }
  → Engine + VpnService path
```

- Decoy / Iranian apps = شکل ترافیک  
- Zero-copy / FQ-CoDel = **کیفیت و پایداری** همان ترافیک  
- هر دو روی **تمام تونل‌های session** اثر می‌گذارند

---

## ۵. UI (تنظیمات هوشمند → GHOST)

**گروه جدید: عملکرد و صف**
- سوئیچ Zero-Copy (Auto / Off / Lean / Socket / Kernel اگر موجود)
- سوئیچ FQ-CoDel (Auto / Userspace / Kernel)
- پیش‌تنظیم بافر TCP/UDP: Auto / Low latency / High throughput
- نمایش وضعیت واقعی: `ZC: lean · Queue: userspace-codel · UDP batch on`

---

## ۶. محدودیت‌های صادقانه اندروید

- بدون روت نمی‌توان qdisc کرنل را آزادانه عوض کرد.
- Zero-copy واقعی کرنل (splice بین TUN و socket) اغلب به روت یا پشتیبانی OEM وابسته است.
- GHOST باید **همیشه fallback** داشته باشد؛ هیچ‌وقت اتصال را به‌خاطر ZC/queue نشکند.

---

## خلاصه

GHOST MOD دیگر فقط anti-DPI و Decoy نیست؛ لایهٔ **Kernel/Perf Policy** هم دارد:

1. Zero-Copy (lean → socket hint → kernel)
2. FQ-CoDel (userspace یا qdisc)
3. TCP/UDP buffer tuning
4. Queue/backlog management با drop هوشمند
