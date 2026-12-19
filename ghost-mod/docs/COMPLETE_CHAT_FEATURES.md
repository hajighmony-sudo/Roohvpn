# خلاصه کامل تمام قابلیت‌های گفتگو — شاخه اتر-هوشمند

این سند جمع‌بندی **کل چت** است: GHOST MOD + تنظیمات پیشرفته + آیکون‌ها + اثر روی کل اپ.

---

## ۱. نقطه ورود UI

- دکمه سبز **تنظیمات** در Bottom Navigation
- **Long-press ۲ ثانیه** → صفحه **تنظیمات هوشمند** (Bento)
- ضربه کوتاه → تنظیمات معمولی

---

## ۲. GHOST MOD (کاشی اصلی تنظیمات هوشمند)

### معرفی
موتور ضد DPI که ترافیک را از تونل عبور می‌دهد، همزمان ترافیک استتارشده می‌سازد و خروجی را شبیه اپ‌های ایرانی (دیجیکالا، ترب، روبیکا، نشان، شاد، اسنپ، دیوار و …) می‌کند.

### حالت دستی — تیک‌ها
- Fragmentation (ClientHello / split-sni / split-1 / split-5)
- TTL Manipulation + Fake Packets
- Header Manipulation (Host case, space, order)
- Desynchronization
- TLS Mimicry / uTLS (Chrome / Firefox / Android)
- Reality Mode
- XTLS-Vision / Dynamic Padding
- Protocol Wrapping (WebSocket / gRPC / XHTTP / QUIC)
- Junk Packet & Shape Randomization
- Double-hop / Multi-hop
- Iranian Traffic Morphing
- Decoy Traffic
- Adaptive Timing & Burst Control
- Covert Channel (سوراخ سیگنال)

### فیلدهای دستی
- اندازه Fragment (۱، ۵، ۱۶، ۳۲)
- TTL جعلی
- لیست SNI
- شدت Padding
- فاصله بسته‌های جعلی
- درصد استتار ایرانی
- تعداد تونل ephemeral همزمان

### حالت خودکار
پر شدن از روی:
- نوع اینترنت و اپراتور (همراه اول / ایرانسل / رایتل / وای‌فای / فیبر)
- سرعت و پایداری
- نوع سیم‌کارت
- الگوی ترافیک کاربر
- سطح DPI (تست سبک)
- packet loss و jitter

کاربر فقط **شدت** را تنظیم می‌کند.

### نوار شدت
| سطح | تکنیک |
|-----|--------|
| کم (۰–۳۵) | Fragment + uTLS + Morphing سبک |
| متوسط (۳۶–۷۰) | + Reality + Vision + Junk + Adaptive |
| زیاد (۷۱–۱۰۰) | + Double-hop + Covert + Decoy + Desync + Shape |

### لایه‌های فنی
1. دستکاری بسته (Local)
2. استتار پروتکل
3. استتار رفتاری ایرانی + Steganography
4. تونل پویا و کرم‌چاله (ephemeral + سوراخ)
5. هوش تطبیقی + مرگ خودخواسته

### اثر سراسری
- با **دکمه اتصال**: `GhostConnectInterceptor` قبل از هر تونل اجرا می‌شود
- تمام تونل‌ها و کل ترافیک session تحت GHOST
- `GhostModManager` + `GhostEngineInterceptor` + `GhostAwareVpnHooks`
- Kernel assist: Userspace Aggressive / Netfilter / eBPF (در صورت دسترسی)

---

## ۳. تنظیمات پیشرفته — لیست کامل قابلیت‌ها

### گروه هسته و موتور
- انتخاب موتور پیش‌فرض (Xray / sing-box / Aether / Auto)
- هسته سفارشی / مسیر هسته
- Chain چند موتور
- Timeout اتصال و تعداد تلاش مجدد
- Keep-alive و Heartbeat

### گروه شبکه و تونل
- MTU سفارشی
- IPv6 (روشن / خاموش / فقط)
- DNS خصوصی + DoH/DoT
- Bypass LAN / Bypass apps
- Per-app proxy
- Always-on VPN + Kill Switch سخت

### گروه ضد DPI و GHOST (پیشرفته)
- دسترسی کامل به تمام تیک‌های دستی GHOST MOD
- سطح Kernel Assist (Userspace / Mark / eBPF)
- شدت پیش‌فرض هنگام اتصال
- اجبار GHOST روی همه پروفایل‌ها
- لاگ سطح‌پایین packet manipulation

### گروه مسیریابی و قوانین
- ویرایش دستی routing rules
- GeoIP / Geosite سفارشی
- Domain strategy (AsIs / UseIP / UseIPv4 …)
- Sniffing و Override destination

### گروه امنیت و حریم خصوصی
- رمزنگاری پروفایل‌ها (Keystore)
- پاک‌سازی خودکار لاگ‌ها
- مخفی کردن اعلان VPN
- قفل برنامه با بیومتریک

### گروه آزمایشی / خطرناک
- Fake DNS
- Allow insecure
- Debug core log level (warning / info / debug / trace)
- Export full diagnostics

---

## ۴. بخش آیکون‌ها (تنظیمات → رابط کاربری → آیکون‌ها)

| نام فارسی | نام انگلیسی | فایل |
|-----------|-------------|------|
| سپر سه‌رنگ | Neon Iran | icon_neon_iran.png |
| طیف نئون | Rainbow Neon | icon_rainbow_neon.png |
| مخملی نارنجی | Fluffy Orange | icon_fluffy_orange.png |
| روح آبی | Ghost Blue | icon_ghost_blue.png |
| سایه سرخ | Crimson Hood | icon_crimson_hood.jpg |

پیشنهاد: آیکون **روح آبی** وقتی GHOST فعال است.

---

## ۵. فایل‌های کد در همین شاخه

```
ghost-mod/
  README.md
  docs/
    COMPLETE_CHAT_FEATURES.md   ← این فایل
    06_FULL_UI_DESIGN_AND_AUTO_LOGIC.md
    00_MASTER… / 01_ANTI_DPI… / 04_… / 05_…
  android/.../ghost/
    GhostLongPressHelper.kt
    global/GhostModManager.kt
    connect/GhostConnectInterceptor.kt
    ui/AppIconCatalog.kt
  config/GHOST_MOD_CONFIG_SCHEMA.json
  native/ (Rust Cargo + C FFI + BUILD)
  ui/ (Bento, LongPress, icons catalog)
```

---

**وضعیت:** محتوای کامل چت + تنظیمات پیشرفته + GHOST MOD روی شاخه `اتر-هوشمند` ثبت شده است.
