# GHOST MOD — Decoy و استتار اپ‌های ایرانی

**شاخه:** اتر-هوشمند  
**مرتبط با:** ایده‌های SNI-Spoofing / dialMode decoy (مثل مسیر CDN مجاز) + استتار رفتاری ایرانی

---

## هدف

وقتی GHOST روشن است، ترافیک از دید شبکه بیشتر شبیه یکی از این‌ها به نظر برسد:

1. **مسیر CDN / دامنهٔ مجاز** (decoy dial — اتصال به IPهای رایج CDN با نام ظاهری مجاز)
2. **رفتار اپ‌های ایرانی روزمره** (روبیکا، دیجیکالا، نشان، ترب، شاد، اسنپ، دیوار، آپارات و …)

این لایه روی همان ConnectionPlan اعمال می‌شود که موقع **دکمه اتصال** برای تمام تونل‌ها فعال است.

---

## حالت‌های Decoy در GHOST

### A) Decoy CDN / Whitelist-style path
- `decoy_dial_enabled`: bool
- `decoy_address`: IP یا host مسیر CDN (مثال مفهومی: رنج Cloudflare)
- `decoy_sni` / `decoy_server_name`: نام ظاهری برای لایه TLS/dial
- `decoy_mode`: `off` | `manual` | `auto`

در حالت `auto`، سیستم از لیست داخلی دامنه‌های پرکاربرد مجاز/عمومی انتخاب می‌کند و با شدت GHOST هماهنگ می‌شود.

> پیاده‌سازی واقعی وابسته به موتور (Xray Reality / Aether dial / sing-box) است؛ GHOST فقط **سیاست و پارامتر** را تزریق می‌کند.

### B) Iranian Apps Decoy (استتار اپ ایرانی)

| شناسه | نام نمایشی | وزن پیش‌فرض در auto |
|-------|------------|---------------------|
| rubika | روبیکا | بالا |
| digikala | دیجیکالا | بالا |
| neshan | نشان | متوسط |
| torob | ترب | متوسط |
| shad | شاد | متوسط |
| snapp | اسنپ | متوسط |
| divar | دیوار | متوسط |
| aparat | آپارات | پایین |
| cafebazaar | کافه‌بازار | پایین |
| mixed | ترکیبی تصادفی | — |

پارامترها:
- `iranian_decoy_enabled`
- `iranian_decoy_apps[]`
- `iranian_decoy_percentage` (۰–۱۰۰ سهم ترافیک استتار)
- `iranian_decoy_depth`: `light` | `medium` | `deep`
- `iranian_decoy_timing`: شبیه‌سازی burst/idle اپ موبایل

### C) Hybrid (پیشنهادی برای شدت متوسط/زیاد)
1. مسیر dial/decoy روی لایه اتصال (CDN-style)
2. روی payload/رفتار: morph اپ ایرانی
3. junk/shape + adaptive timing از لایه‌های قبلی GHOST

---

## اتصال به نوار شدت

| شدت | Decoy CDN | Iranian Apps | Hybrid |
|-----|----------|--------------|--------|
| کم | اختیاری / سبک | درصد پایین | خیر |
| متوسط | auto | درصد متوسط + چند اپ | ترجیحی |
| زیاد | auto + rotation | درصد بالا + deep + decoy traffic | بله |

---

## UI در تنظیمات هوشمند (کاشی GHOST)

**گروه جدید: Decoy**
- سوئیچ Decoy CDN path
- فیلد Address / ServerName (دستی) یا Auto
- سوئیچ استتار اپ ایرانی
- انتخاب چندتایی اپ‌ها (چیپ)
- اسلایدر درصد
- عمق: سبک / متوسط / عمیق
- پیش‌نمایش وضعیت: «در حال decoy → روبیکا + CDN path»

---

## وضعیت زنده (Banner / Server list)

متن‌های نمونه:
- `GHOST · Decoy: CDN path`
- `GHOST · استتار: روبیکا ۵۵٪`
- `GHOST · Hybrid · شدت متوسط`

روی ServersScreen: از `GhostServersBanner` + فیلتر DPI-ready استفاده شود.

---

## نکات معماری (بدون جزئیات بسته)

- GHOST = **سیاست سراسری** قبل از Connect
- موتور واقعی (Xray / sing-box / Aether) پارامترهای outbound را از `ConnectionPlan.engineExtras` می‌گیرد
- روی اندروید بدون روت: مسیر userspace / VpnService
- zero-copy و تکنیک‌های سطح کرنل فقط در صورت دسترسی و پلتفرم مناسب

---

## خلاصه برای توسعه‌دهنده

```
GHOST enabled
  → mode manual|auto
  → intensity
  → decoy_cdn { enabled, address, server_name, mode }
  → iranian_apps { enabled, apps[], percentage, depth, timing }
  → existing: fragment, reality, morph, ephemeral, covert
  → on Connect: inject into all tunnels
```
