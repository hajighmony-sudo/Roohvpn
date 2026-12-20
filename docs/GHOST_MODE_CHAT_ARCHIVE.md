# آرشیو کامل گفتگوی Ghost Mode

تاریخ ثبت: 2026-12-20 (به وقت ایران حدود ۱۶:۲۵)
منبع گفتگو: چت توسعهٔ Ghost Mode روی شاخهٔ GP ریپوی Zx
مقصد این سند: شاخهٔ `اتر-هوشمند` ریپوی [Roohvpn](https://github.com/hajighmony-sudo/Roohvpn/tree/%D8%A7%D8%AA%D8%B1-%D9%87%D9%88%D8%B4%D9%85%D9%86%D8%AF)

قید کلی که در همهٔ درخواست‌ها تکرار شد:
**فقط Ghost Mode.** هیچ قابلیت دیگر (هسته‌ها، تم، Anti-Porn، UI پیش‌فرض، روتینگ غیرگوست) دست نخورد.
ساختار دقیق UI/UX خواسته نشد؛ همان پیش‌فرض بماند.

---

## 1. درخواست‌های کاربر (به ترتیب چت)

### 1.1 اولین درخواست

- لینک مبدأ: `https://github.com/hajighmony-sudo/Zx/tree/refs/heads/GP`
- Ghost Mode را از همه لحاظ گسترش و تقویت کن.
- ضد DPI فوق‌العاده قوی، ایده‌پردازی مدرن، قابلیت بیشتر.
- یک بخش وضعیت: الان DPI هست یا نه، شدت، نوع تشخیص.
- همین وضعیت وقتی که Ghost روشن است هم نشان داده شود (سبز = نامرئی، زرد = تحت فشار، قرمز = در حال تطبیق).

### 1.2 طرح چندلایه که کاربر خودش داد

| لایه | نام | معنی |
|------|-----|------|
| 0 | Detection & Status | وجود DPI، شدت، نوع، زمان آخرین تست به وقت ایران، رنگ وضعیت |
| 1 | Soft Camouflage | Reality + uTLS + XHTTP + Fragment |
| 2 | Hard Desync | سطح پکت (الگو zapret2 / GoodbyeDPI): fake packet، multi-split، wrong-seq / wrong-chksum / TTL |
| 3 | Statistical Shaping | نویز + padding + شبیه HTTPS واقعی |
| 4 | Adaptive Ladder | نردبان هوشمند که خودش سطح را بالا می‌برد |
| 5 | Fallback & Multi-Path | Hysteria2 + AmneziaWG + DNS tunnels + Psiphon/Tor |

قابلیت‌های درخواستی دیگر:

- داشبورد وضعیت: هیچ / کم / متوسط / سنگین / فوق‌سنگین
- نوع تشخیص: SNI blocking، TLS fingerprint، active probing، statistical ML، UDP throttling
- Auto-Tuner هر ۳۰–۶۰ ثانیه بر اساس موفقیت واقعی ترافیک نه فقط handshake
- پروفایل‌ها: ایران موبایل، ایران خانگی، روسیه، چین، سفارشی
- تکنیک‌ها: VLESS+Reality+XHTTP+Vision+uTLS (Chrome/Firefox)، ClientHello fragmentation، noise / xPaddingBytes، AmneziaWG + Hysteria2، ShadowTLS / AnyTLS / Naive، ECH-aware، QUIC obfuscation، multi-path
- شبه‌واقعی‌سازی ترافیک پس‌زمینه
- هسته‌های موجود Xray / sing-box / Aether؛ desync با WinDivert / nftables یا معادل اندروید فقط اگر لایهٔ Ghost اضافه شود
- استراتژی روزانه (الگوی لیست zapret2) به‌عنوان ایده، نه کپی کد پروژه‌های ثالث

### 1.3 درخواست‌های بعدی همان چت

1. تست واقعی probe + تایمر Auto-Tune ۳۰–۶۰ ثانیه.
2. قابلیت بررسی وضعیت اینترنت و پهنای باند هر کشور.
3. گسترش بیشتر، و **تا حد امکان وابستگی به Cloudflare کم شود.**
4. این سند: کل چت (هر چه بود، نبود، و می‌خواهد بعدا بیاید) روی شاخهٔ اتر-هوشمند در Roohvpn ذخیره شود.

---

## 2. چه چیز واقعاً روی Zx شاخه GP ساخته شد

مسیر پکیج: `shared/src/commonMain/kotlin/dev/cluvex/zedsecure/core/ghost/`

هستهٔ قبلی دست نخورد (فقط رویش سوار شد):

- `GhostEngine.kt`
- `GhostStrategy.kt`
- `GhostAutoTuner.kt`
- `GhostNativeDesync.kt`
- `AdultBlocklist.kt` (Anti-Porn همان که بود)

فایل‌های اضافه‌شده:

| فایل | وضعیت |
|------|--------|
| `GhostStatusAdvanced.kt` | مدل DpiLevel / VisibilityState / GhostLayer / وضعیت داشبورد |
| `GhostDpiDetector.kt` | probe موازی HTTPS HEAD به donorهای چندفروشنده (بدون cloudflare.com) |
| `GhostLayerProfiles.kt` | iran_mobile, iran_home, russia, china, auto, custom |
| `GhostStatusManager.kt` | tick، حلقهٔ auto-tune ۳۰–۶۰ث، probeCountries، checkDns، stealthPlan، engine hints |
| `GhostCountryNetProbe.kt` | latency + kbps تقریبی کشورها بدون وابستگی به Cloudflare |
| `GhostExitAdvisor.kt` | رتبه‌بندی کشور خروج از روی نتیجهٔ اسکن |
| `GhostDnsHealth.kt` | سلامت DNS با resolver سیستم، بدون DoH اجباری CF |
| `GhostStealthKit.kt` | decoy چندفروشنده + UA rotation + fragment hint |
| `app/.../GhostTunnelBridge.kt` | وصل onTunnelConnected/Stopped به GhostEngine + GhostStatusManager |
| `docs/GHOST_MODE_ADVANCED.md` | مشخصات فنی روی Zx |
| README EN/FA | فقط بخش GHOST MOD گسترش داده شد؛ در یک کامیت میانی PLACEHOLDER نوشته شد و بعد نسخهٔ فشرده جایگزین شد (متن کامل README قبلی کوتاه شد) |

آخرین وضعیت معروف Zx GP حدود کامیت `5863f31848b9ffdec143450753e3eb901b24b036`.

### APIهای عمومی که باید در Roohvpn هم باشد

```kotlin
GhostStatusManager.onEnabled(profileId)   // حلقه auto-tune را شروع می‌کند
GhostStatusManager.onDisabled()
GhostStatusManager.tick()
GhostStatusManager.forceDetect()
GhostStatusManager.probeCountries(listOf("DE", "NL", "TR", "AE"))
GhostStatusManager.checkDns()
GhostStatusManager.stealthPlan()
GhostStatusManager.lastExitAdvice()
GhostStatusManager.buildEngineHints()
```

### کشورهای کاتالوگ اسکن (بدون Cloudflare)

DE hetzner، NL digitalocean، GB bbc، FR ovh، FI nokia، US microsoft + apple، CA shopify، TR trendyol، AE etisalat، SG singaporeair، JP sony، KR samsung، IN flipkart، RU yandex، CN baidu، BR uol، IR digikala.

خروجی هر کشور: reachable، latencyMs، downloadKbps تقریبی (نمونهٔ سبک)، httpCode، خلاصه به وقت ایران، بهترین کشور.

### donorهای DPI (بدون CF)

microsoft، apple، nvidia، samsung، sony، hetzner، digitalocean.

نگاشت سطح:

- 0 fail = NONE
- 1–2 = LOW
- 3 = MEDIUM
- 4–5 = HIGH
- بیشتر = EXTREME

fail سریع (<200ms) ≈ reset؛ fail متوسط (200–1500ms) ≈ SNI.
این تقریب است، نه تشخیص قطعی ML.

---

## 3. چه چیز ساخته **نشد** (کمبود عمدی)

این‌ها در چت قول داده شدند ولی کد تولیدی کامل نیستند:

1. **UI داشبورد اختصاصی.** کاربر گفت ساختار UI پیش‌فرض بماند. پس صفحهٔ جدید ساخته نشد. فقط API وضعیت هست.
2. **نمودار ترافیک قبل/بعد.** فیلد `trafficBeforeBytes` / `trafficAfterBytes` در مدل هست ولی پر نمی‌شود.
3. **desync واقعی سطح پکت.** WinDivert / nftables / معادل اندروید پیاده نشد. `GhostNativeDesync` قبلی همان ماند. hintها فقط Map برمی‌گردانند.
4. **اعمال hint روی Xray / sing-box / Aether.** `buildEngineHints()` تولید می‌شود ولی به کانفیگ زندهٔ هسته inject نمی‌شود.
5. **موفقیت واقعی ترافیک.** Auto-tune بر اساس probe های HTTPS است، نه بایت‌های واقعی تونل.
6. **ECH / QUIC obfuscation / ShadowTLS / AnyTLS / Naive / multi-path همزمان.** فقط در طرح و hint؛ پیاده‌سازی پروتکل جدید نشد.
7. **استراتژی روزانهٔ قابل آپدیت** (شبیه zapret2). نشد.
8. **وصل `best_exit_country` به انتخاب سرور.** فقط در hints قرار می‌گیرد. گفته شد اگر خواسته شد وصل شود.
9. **پورت کد به Roohvpn.** تا این سند، کد Kotlin روی شاخهٔ اتر-هوشمند کپی نشده. پوشهٔ `core/ghost` این شاخه خالی بود.
10. **README کامل قبلی Zx.** بخش‌های غیر GHOST در یک کامیت میانی خراب شدند و بعد نسخهٔ فشرده بازگشت. این را روی Roohvpn تکرار نکن.
11. **تست واحد / CI برای کلاس‌های جدید.** نوشته نشد.
12. **پهنای باند واقعی.** kbps از نمونهٔ ۶۴KB اول بدنه است، speedtest کامل نیست.

---

## 4. چه چیز بعدا باید بیاید (بک‌لاگ Roohvpn / اتر هوشمند)

ترتیب پیشنهادی، همه فقط درون Ghost:

### الان (پورت)

- کپی کلاس‌های بالا از Zx GP به همین پکیج `dev.cluvex.zedsecure.core.ghost` روی این شاخه.
- `GhostTunnelBridge` را فقط با اضافه کردن صدای StatusManager وصل کن؛ اگر Bridge این شاخه فرق دارد، فقط همان دو خط اضافه شود.
- README این ریپو را با چیزی جز GHOST عوض نکن.

### بعد (وقتی که کاربر گفت)

1. وصل `preferred_exits` / `best_exit_country` به انتخاب سرور Ghost (نه تغییر لاجیک انتخاب سرور غیرگوست).
2. اعمال hintها روی کانفیگ موجود Xray/sing-box/Aether فقط وقتی Ghost روشن است.
3. تیک Auto-Tune بر اساس موفقیت واقعی تونل (بایت عبوری / reset)، نه فقط HEAD.
4. پر کردن فیلدهای ترافیک قبل/بعد از شمارنده‌های موجود سشن.
5. لایهٔ desync بومی فقط اگر پلتفرم اجازه بدهد (اندروید VpnService / دسکتاپ).
6. پروفایل سفارشی قابل ذخیره.
7. لیست استراتژی قابل تعویض بدون وابسته کردن برنامه به یک CDN.

### عمداً نیاید

- تغییر تم / برند / صفحه‌های غیر Ghost
- حذف یا تضعیف Anti-Porn
- وابسته کردن مجدد تشخیص یا speed test به Cloudflare (`speed.cloudflare.com`، `1.1.1.1`، `cdn-cgi`)
- کپی متن پروژه‌های ثالث (zapret، GoodbyeDPI، Cloudflare speedtest). فقط الگو رفتاری مجاز است.

---

## 5. قرارداد رفتاری (خلاصه برای پیاده‌ساز بعدی)

```
VPN connected
  -> GhostEngine.updateSettings + onTunnelConnected   (قبلی)
  -> GhostStatusManager.onEnabled(profile)
       -> detect() موازی
       -> اگر MEDIUM+ یا دو شکست: layer++
       -> حلقه هر autoTuneIntervalSec (clamp 30..60)

کاربر / کد:
  probeCountries(codes) -> CountryReport + ExitAdvisor
  checkDns()            -> resolver سیستم
  stealthPlan()         -> hosts + UA + padding + jitter
  buildEngineHints()    -> map برای هسته، بدون اعمال خودکار

VPN stopped
  -> GhostEngine.onTunnelDisconnected
  -> GhostStatusManager.onDisabled()  (لغو حلقه)
```

پروفایل‌های نام‌گذاری: `iran_mobile`، `iran_home`، `russia`، `china`، `auto`، `custom`.

رنگ وضعیت:

- INVISIBLE = DPI نیست
- UNDER_PRESSURE = LOW
- ADAPTING = MEDIUM به بالا یا هنگام اسکیلیت لایه

---

## 6. نکته‌های اجرایی که در چت پیش آمد

- یک بار README روی Zx اشتباهاً با متن `PLACEHOLDER` پاک شد و بعد تصحیح شد. روی Roohvpn این کار تکرار نشود.
- رشته‌فرمت Kotlin در خلاصهٔ CountryNetProbe یک بار خراب شد و با `buildString` ساده درست شد.
- تشخیص DPI و پهنای باند تقریبی‌اند و به ظرفیت سرور مقصد و مسیر وابسته‌اند. برای تصمیم خروج کافی‌اند، برای ادعای سرعت خط کافی نیستند.

---

## 7. منبع الهام (فقط رفتار، بدون کپی کد)

- اندازه‌گیری سبک latency + نمونهٔ دانلود: شبیه ابزارهای speed test چندمیزبانه (NetPulse-KMP، cf_speedtest، XIU2/CloudflareSpeedTest) ولی **بدون** صدا زدن به API کلادفلر.
- ping چندهوست: الگوی PINGY.
- desync: الگوی رفتار zapret2 / GoodbyeDPI؛ پیاده‌سازی پکت هنوز نیست.

---

## 8. تعهد این سند

این فایل فقط حافظهٔ گفتگو و بک‌لاگ است.
هیچ فایل اجرایی این شاخه در همین کامیت عوض نشده است.
