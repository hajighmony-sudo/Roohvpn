# اتر هوشمند / هسته اتر — گسترش بر اساس PattNG و ArasClient

مراجع مفهومی (نه کپی کد):
- https://github.com/patterniha/PattNG
- https://github.com/ArasTey/ArasClient
- هسته Aether (CluvexStudio / patterniha fork)

---

## ۱. پروتکل‌های هسته اتر (تکمیل)

| شناسه | معنی | کاربرد |
|--------|------|--------|
| `wg` | WireGuard WARP | پایه |
| `masque` | MASQUE (HTTP/3 یا HTTP/2) | شبکه‌های محدود |
| `gool` | WireGuard-over-MASQUE | دو پرش |
| `mim` | MASQUE-in-MASQUE | دو پرش تو در تو |
| `wiw` | WARP-in-WARP | در صورت پشتیبانی هسته |

**حامل‌های کمکی (PattNG/Aras):**
- Psiphon: داخل تونل / دور تونل / تنها
- Tor (PT): مشابه
- Handshake helper از طریق منطقه یا SOCKS/HTTP پروکسی (IPv4 و IPv6)

---

## ۲. dialMode / SNI-Spoofing presets (PattNG)

پیش‌فرض‌های پیشنهادی در پروفایل اتر (hint به هسته، نه تزریق بسته در اپ):

| preset | نقش |
|--------|------|
| `oob.0` | out-of-band سبک |
| `oob.0,0` | oob تقویت‌شده |
| `ttl.10` | TTL محدود |
| `Decoy222.auto.*` | decoy ClientHello قبل از handshake واقعی |
| `off` / خالی | بدون decoy dial |

با **GHOST روشن**: اگر decoy CDN یا hybrid فعال باشد، `dialMode` ترجیحی از سیاست GHOST پر می‌شود.

---

## ۳. Smart MASQUE SNI Manager (ArasClient)

حالت‌ها:
- **AUTO** — استخر SNI را روی تونل واقعی تست می‌کند؛ اولین نام موفق را نگه می‌دارد
- **MANUAL / CUSTOM** — یک نام ثابت
- **DEFAULT** — SNI پیش‌فرض هسته

استخر دستگاه‌محور قابل ویرایش؛ انتخاب per-profile ذخیره می‌شود.
پیش‌فرضهای رایج PattNG: مثلاً نام‌های عمومی مجاز (مثل chess.com در تاریخچه commitها).

---

## ۴. اسکن و هویت WARP

- **Scan endpoint**: هسته کوتاه‌عمر؛ آدرس خالی = جاروب و نگه داشتن سریع‌ترین
- **Get/Reset WARP key**: ثبت هویت؛ شکست نباید کلید سالم قبلی را پاک کند مگر Reset صریح
- اسکن معمولاً با VPN خاموش؛ ثبت کلید گاهی با VPN روشن (محدودیت Cloudflare API)
- پینگ ICMP به گیت‌وی WARP معیار نیست؛ قضاوت با connect واقعی

---

## ۵. Smart Connect (Aras)

```
Test → Measure → Sort → Select → Connect
```

برای پروفایل‌های اتر + بقیه سرورها:
- تست تأخیر همزمان
- مرتب‌سازی سراسری
- اتصال خودکار به بهترین قابل‌دسترس
- برای اتر: اولویت با موفقیت handshake نه ICMP

با **DPI یاب**: اگر `dpiLevel` بالا باشد، Smart Connect ترجیح می‌دهد masque/gool + dialMode decoy + GHOST شدت بالاتر.

---

## ۶. Exit node و زنجیره

- Exit node: تونل اتر از طریق یک پروفایل دیگر خارج شود (freedom اگر خالی)
- Entry hop: `User → Aether → VLESS/Hysteria/…` (درخواست رایج PattN)
- یک هسته اتر در session (چند outbound SOCKS به همان listener مجاز است)

---

## ۷. گزینه‌های پیشرفته هسته (Aether 2.5.x سطح محصول)

- IP version: IPv4 / IPv6 / dual
- MASQUE transport: h2 / h3
- HTTP/3 flow opener: Auto / STUN / QUIC v2 / Off
- Fragmentation / ECH روی حامل h2 (در صورت پشتیبانی)
- Keepalive، reconnect timers، data-check، profile-retry
- Upstream proxy / SO_MARK (دسکتاپ/روت)
- Gateway TLS pinning، resource profile
- Zero Trust / organization gateway (در صورت استفاده سازمانی)

---

## ۸. پل GHOST ↔ اتر

```
Connect
  → GhostConnectInterceptor (اگر GHOST on)
  → perEngineExtras["aether"]
  → AetherSmartPolicy.apply(extras)
  → libaether + پروفایل (protocol, dialMode, sniMode, scan, underlay)
  → ترافیک از داخل تونل عبور می‌کند
```

| GHOST | اثر روی اتر |
|-------|-------------|
| intensity low | wg/masque ساده، dialMode سبک |
| medium | masque + SNI AUTO + decoy optional |
| high | gool/mim ترجیحی، Decoy222، Psiphon underlay در صورت نیاز |
| iranian decoy | timing/behavior hints (نه جعل دامنه اپ) |
| zero_copy / queue | hint به مسیر رله تونل |

---

## ۹. aether:// و پایداری تنظیمات

- لینک `aether://` و import/export باید protocol، scan، obfuscation، IP version، transport، dialMode، SNI mode، Psiphon/Tor flags را حفظ کند (الگوی Aras: settings survive round-trip).
- بدون IP/port: آخرین endpoint موفق → در شکست، اسکن مجدد خودکار.
