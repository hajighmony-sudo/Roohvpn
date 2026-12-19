# GHOST روشن/خاموش (الگوی ZX) + DPI یاب کامل

## GHOST — سوئیچ روشن/خاموش مثل پورت ZX

الگوی `GhostZxStatusManager`:
- `onEnabled(profileId)` → موتور روشن، پروفایل (auto/iran_mobile/…)، شروع تشخیص
- `onDisabled()` → خاموش کامل، پاک‌سازی وضعیت
- `buildEngineHints()` → نقشه hint برای همه هسته‌ها

ادغام با `GhostModManager`:
```text
setEnabled(true)  → GhostModEngine.start() + GhostZxStatusManager.onEnabled("auto")
setEnabled(false) → Engine.stop() + GhostZxStatusManager.onDisabled()
```

نردبان ۶ لایه ZX داخل GHOST فعال است وقتی روشن باشد:
0 تشخیص · 1 استتار نرم · 2 دسینک · 3 شکل‌دهی · 4 نردبان تطبیقی · 5 مسیر جایگزین

همه قابلیت‌های قبلی GHOST (Decoy اپ ایرانی، CDN, Zero-Copy, FQ-CoDel, multi-engine, Aether tunnel) **فقط وقتی enabled=true** اعمال می‌شوند.

---

## DPI یاب — فاز تعریف کامل (بدون روت)

کاشی تنظیمات: **DPI یاب** — حالا منطق مشخص شده است.

### A) کیفیت و تأخیر
- RTT چند مقصد مستقل (min/avg/max)
- Jitter / PDV
- TCP Connect Time
- TLS Handshake Duration
- DNS Resolution Time
- TTFB
- Packet Loss (تقریبی از نمونه‌ها)
- Timeout / اتصال نیمه‌کاره
- Loaded Latency / نشانه‌های Bufferbloat
- MTU / Path MTU اکتشافی سبک

### B) IP و اپراتور
- Public IPv4/IPv6، Private IP
- ASN / ISP / Carrier (از lookup عمومی یا Telephony)
- MCC/MNC، کشور تقریبی
- Cellular / Wi-Fi / Ethernet
- Roaming
- نشانه‌های CGNAT / تغییر IP و Gateway در زمان
- Dual-stack، DNS resolver، نشانه DoH در صورت قابل تشخیص

### C) نشانه‌های middlebox / DPI (heuristic)
- ناهنجاری SNI/TLS در چند هدف
- پاسخ HTTP غیرمنتظره
- دسترس‌پذیری QUIC
- Protocol reachability
- الگوی Timeout
- Path variation
- Throttling indicators (افت ناگهانی نسبت به سیگنال رادیویی خوب)

### D) شبکه userspace بدون روت
از TrafficStats / NetworkCapabilities / LinkProperties:
- RX/TX bytes & packets (تقریبی)
- Interface MTU، حالت رابط
- شمارنده‌های در دسترس بدون root
(مواردی مثل congestion window کامل کرنل بدون روت در دسترس نیست — در گزارش «N/A / limited»)

### E) رادیو موبایل (Android API)
در صورت permission:
- LTE: RSRP, RSRQ, RSSI, RSSNR/SINR, CQI, TA, PCI, EARFCN
- NR: SS-RSRP/RSRQ/SINR, CSI-*, NR-ARFCN, PCI/NCI
- CellId, TAC/LAC, MCC/MNC, Band, BW, CA در صورت API

### خروجی DPI یاب
```json
{
  "dpi_score": 0-100,
  "dpi_level": "none|low|medium|high|extreme",
  "suggested_ghost_intensity": 0-100,
  "latency": {...},
  "ip_operator": {...},
  "radio": {...},
  "anomalies": [...],
  "timestamp": ...
}
```
می‌تواند به `GhostModEngine.runAutomaticAnalysis()` شدت پیشنهادی بدهد.

### پروژه‌های مرتبط GitHub (الهام / مطالعه)
- patterniha/SNI-Spoofing — دستکاری هدر و دور DPI (مرجع مفهومی)
- netty/quic یا پروژه‌های reachability QUIC
- Cloudflare speed/trace ایده‌های TTFB/RTT چندمنطقه‌ای
- Android TelephonyManager / CellInfo مستندات رسمی برای رادیو
- iperf/bufferbloat تست‌های loaded latency (الگوی اندازه‌گیری نه کپی کد)
