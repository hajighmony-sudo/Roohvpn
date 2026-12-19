# طراحی کامل قابلیت GHOST MOD
(برای صفحه «تنظیمات هوشمند» با کاشی‌های بنتو)

---

## معرفی کلی GHOST MOD

GHOST MOD یک موتور ضد DPI پیشرفته است که با روشن شدن، ترافیک کاربر را از داخل تونل عبور می‌دهد و همزمان ترافیک استتارشده تولید می‌کند.
هدف آن این است که ترافیک واقعی کاربر از نظر DPI غیرقابل‌طبقه‌بندی یا بسیار شبیه ترافیک روزمره اپ‌ها و سایت‌های ایرانی به نظر برسد.

صفحه تنظیمات هوشمند با نگه‌داشتن دو ثانیه‌ای روی آیکون تنظیمات باز می‌شود و کاشی‌های بنتو دارد. یکی از کاشی‌های اصلی **GHOST MOD** است.

با زدن دکمه **اتصال**، اگر GHOST روشن باشد، به‌صورت خودکار روی تمام تونل‌ها و کل ترافیک آن session اثر می‌گذارد.

---

## دو حالت اصلی

### ۱. حالت دستی (Manual)

کاربر می‌تواند تیک‌ها را بزند و فیلدها را پر کند.

**تیک‌ها و گزینه‌های اصلی:**
- فعال‌سازی Fragmentation (تکه‌تکه کردن ClientHello و بسته‌های اولیه)
- TTL Manipulation + Fake Packets
- Header Manipulation (Host case, space, order)
- Desynchronization
- TLS Mimicry / uTLS (شبیه‌سازی Chrome / Firefox / Android)
- Reality Mode (استفاده از گواهی واقعی سایت‌های خارجی یا داخلی)
- XTLS-Vision / Padding پویا
- Protocol Wrapping (WebSocket / gRPC / XHTTP / QUIC)
- Junk Packet & Shape Randomization
- Double-hop / Multi-hop
- Iranian Traffic Morphing (استتار به شکل دیجیکالا، ترب، روبیکا، نشان، شاد و…)
- Decoy Traffic (تولید ترافیک طعمه‌ای)
- Adaptive Timing & Burst Control
- Covert Channel (کانال سیگنال مخفی داخل ترافیک استتارشده)

**فیلدهای قابل تنظیم:**
- اندازه قطعات Fragment (مثلاً ۱، ۵، ۱۶، ۳۲ بایت)
- مقدار TTL جعلی
- لیست SNIهای مجاز / هدف
- شدت Padding
- فاصله زمانی بین بسته‌های جعلی
- درصد ترافیک استتار ایرانی
- تعداد تونل‌های همزمان ephemeral

#### جدول UI — Packet Manipulation

| تیک / فیلد | نوع | پیش‌فرض |
|------------|-----|--------|
| Fragmentation | Switch | روشن |
| روش Fragment | Select | split-sni |
| اندازه قطعات | Multi | 1,5,16,32 |
| TTL + Fake Packets | Switch | روشن |
| مقدار TTL | Number/Auto | auto |
| Header Manipulation | Switch | روشن |
| Desynchronization | Switch | روشن |
| Out-of-order | Switch | خاموش |
| Random Padding | Switch | روشن |

#### جدول UI — Protocol

| تیک / فیلد | نوع | پیش‌فرض |
|------------|-----|--------|
| uTLS | Switch | روشن |
| فینگرپرینت | Select | chrome |
| Reality | Switch | روشن |
| SNI list | Text | auto |
| XTLS-Vision | Switch | روشن |
| Protocol Wrapping | Switch | روشن |
| Junk & Shape | Switch | روشن |
| Double-hop | Switch | خاموش |

#### جدول UI — Iranian Morph + Wormhole

| تیک / فیلد | نوع | پیش‌فرض |
|------------|-----|--------|
| Morphing ایرانی | Switch | روشن |
| سرویس‌ها | Multi | rubika, digikala, neshan, torob, shad |
| درصد استتار | Slider | 70 |
| عمق Steganography | Select | medium |
| Decoy Traffic | Switch | روشن |
| Covert Channel | Switch | روشن |
| Ephemeral Tunnels | Switch | روشن |
| عمر تونل (ث) | Number | 90 |
| max concurrent | Number | 4 |
| خودترمیمی | Switch | روشن |

### ۲. حالت خودکار (Automatic)

سیستم بر اساس شرایط واقعی کاربر تنظیمات را پر می‌کند:
- نوع اینترنت (همراه اول، ایرانسل، رایتل، وای‌فای خانگی، فیبر و…)
- سرعت فعلی و پایداری اتصال
- نوع سیم‌کارت و اپراتور
- الگوی ترافیک معمول کاربر (روبیکا، دیجیکالا، نشان و…)
- وجود یا شدت DPI (تست‌های سبک داخلی)
- میزان packet loss و jitter

بعد از تشخیص، فیلدها خودکار پر می‌شوند و کاربر فقط شدت را تنظیم می‌کند.

| داده ورودی | پارامترهای پرشونده |
|------------|---------------------|
| نوع اتصال | شدت پایه، اولویت Morphing |
| اپراتور | Reality، Fragment، Double-hop |
| سرعت / پایداری | شدت، Junk، Padding |
| loss / jitter | Adaptive Timing |
| الگوی ترافیک | وزن سرویس‌های Morph |
| سطح DPI | شدت پیشنهادی، Desync |

**قوانین:** همیشه Fragment+uTLS؛ موبایل ایرانی → Morphing+Reality؛ DPI بالا → شدت≥70؛ loss بالا → کاهش Junk.

---

## نوار شدت (Intensity Slider)

| سطح | توضیح | تکنیک‌های اصلی |
|-----|--------|----------------|
| **کم** | سبک و کم‌مصرف | Fragmentation پایه + TLS Mimicry + Iranian Morphing سبک |
| **متوسط** | تعادل امنیت و سرعت | + Reality + XTLS-Vision + Junk + Adaptive Timing |
| **زیاد** | حداکثر مقاومت | + Double-hop + Covert + Decoy + Desync + Shape قوی |

نوار می‌تواند پیوسته ۰ تا ۱۰۰ باشد.

---

## قابلیت‌های فنی عمیق

**لایه ۱ – دستکاری بسته (Local)**
- Fragmentation هوشمند (split-sni، split بعد از header، out-of-order)
- Fake Packet با TTL پایین و checksum اشتباه
- Header و Sequence Manipulation
- Desynchronization فعال

**لایه ۲ – استتار پروتکل**
- uTLS با فینگرپرینت واقعی
- Reality (گواهی واقعی)
- XTLS-Vision و padding پویا
- پیچیدن داخل WebSocket / XHTTP / QUIC
- Shape Randomization و Junk Packet

**لایه ۳ – استتار رفتاری ایرانی**
- شبیه‌سازی دیجیکالا، ترب، روبیکا، نشان، شاد، اسنپ و…
- Steganography داخل ترافیک واقعی
- Decoy Traffic

**لایه ۴ – تونل پویا و کرم‌چاله**
- تونل‌های کوتاه‌عمر (ephemeral)
- ادغام و شکافت برای «سوراخ» سیگنال
- کانال مخفی و نیمه‌مخفی
- خودترمیمی مسیر

**لایه ۵ – هوش تطبیقی**
- تشخیص نوع و شدت DPI
- تنظیم خودکار بر اساس سرعت، اپراتور، رفتار
- پیش‌بینی واکنش DPI
- حالت «مرگ خودخواسته»

---

## نکات رابط کاربری (کاشی بنتو)

- کاشی GHOST MOD با آیکون شبح یا موج محو
- یک ضربه: روشن/خاموش سریع
- نگه‌داشتن یا ورود: تنظیمات کامل (دستی/خودکار + نوار شدت)
- وضعیت زنده: «در حال استتار به روبیکا»، «تونل ephemeral فعال»، «شدت: متوسط»

---

## آیکون‌ها (تنظیمات → رابط کاربری → آیکون‌ها)

| نام فارسی | نام انگلیسی | فایل |
|-----------|-------------|------|
| سپر سه‌رنگ | Neon Iran | icon_neon_iran.png |
| طیف نئون | Rainbow Neon | icon_rainbow_neon.png |
| مخملی نارنجی | Fluffy Orange | icon_fluffy_orange.png |
| روح آبی | Ghost Blue | icon_ghost_blue.png |
| سایه سرخ | Crimson Hood | icon_crimson_hood.jpg |

---

## اثر سراسری و دکمه اتصال

- GhostModManager (سراسری)
- GhostConnectInterceptor.onConnectPressed() قبل از هر تونل
- GhostEngineInterceptor → hints برای Xray/sing-box/Aether
- GhostAwareVpnHooks → به‌روزرسانی زنده VpnService
- Kernel assist: Userspace Aggressive / Netfilter / eBPF (در صورت دسترسی)
