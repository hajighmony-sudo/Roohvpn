# طراحی کامل GHOST MOD + جدول UI + منطق حالت خودکار

**منبع:** تمام گفتگوی طراحی GHOST MOD  
**پروژه:** Roohvpn / اتر-هوشمند

---

## معرفی کلی

GHOST MOD یک موتور ضد DPI پیشرفته است که با روشن شدن:

1. ترافیک کاربر را از داخل تونل عبور می‌دهد.
2. همزمان ترافیک استتارشده تولید می‌کند.
3. هدف: ترافیک از نظر DPI غیرقابل‌طبقه‌بندی یا بسیار شبیه ترافیک روزمره اپ‌ها و سایت‌های ایرانی باشد.

صفحه **تنظیمات هوشمند** با نگه‌داشتن **۲ ثانیه** روی دکمه سبز «تنظیمات» (Bottom Nav) باز می‌شود و کاشی‌های بنتو دارد. یکی از کاشی‌های اصلی **GHOST MOD** است.

با زدن دکمه **اتصال**، اگر GHOST روشن باشد، به‌صورت خودکار روی **تمام تونل‌ها و کل ترافیک** آن session اثر می‌گذارد.

---

## دو حالت اصلی

### ۱. حالت دستی (Manual) — جدول تیک‌ها و فیلدها

#### گروه Packet Manipulation

| تیک / فیلد | نوع | پیش‌فرض | توضیح |
|------------|-----|---------|--------|
| Fragmentation | Switch | روشن | تکه‌تکه کردن ClientHello و بسته‌های اولیه |
| روش Fragment | Chip/Select | split-sni | split-sni / split-1 / split-5 / after-tls-header |
| اندازه قطعات | Multi | 1,5,16,32 | بایت |
| TTL Manipulation + Fake Packets | Switch | روشن | بسته‌های جعلی با TTL پایین |
| مقدار TTL جعلی | Number/Auto | auto | |
| Header Manipulation | Switch | روشن | |
| Host case | Check | true | |
| Remove space | Check | true | |
| Extra space | Check | false | |
| Reorder | Check | false | |
| Desynchronization | Switch | روشن | |
| Out-of-order | Switch | خاموش | |
| Random Padding | Switch | روشن | |
| شدت Padding | Slider | متوسط | |

#### گروه Protocol Obfuscation

| تیک / فیلد | نوع | پیش‌فرض | توضیح |
|------------|-----|---------|--------|
| TLS Mimicry / uTLS | Switch | روشن | |
| فینگرپرینت | Select | chrome | chrome / firefox / android / ios / custom |
| Reality Mode | Switch | روشن | گواهی واقعی |
| لیست SNI | Text/List | auto | |
| XTLS-Vision / Dynamic Padding | Switch | روشن | |
| Protocol Wrapping | Switch | روشن | |
| انواع Wrapping | Multi | xhttp, websocket | websocket / grpc / xhttp / quic |
| Junk Packet & Shape Randomization | Switch | روشن | |
| Double-hop / Multi-hop | Switch | خاموش | |
| تعداد hop | Number | 2 | |

#### گروه Iranian Traffic Morphing

| تیک / فیلد | نوع | پیش‌فرض | توضیح |
|------------|-----|---------|--------|
| فعال‌سازی Morphing ایرانی | Switch | روشن | |
| سرویس‌های هدف | Multi | rubika, digikala, neshan, torob, shad | + اسنپ، دیوار، آپارات، کافه‌بازار |
| درصد ترافیک استتار | Slider 0–100 | 70 | |
| عمق Steganography | Select | medium | low / medium / deep |
| Decoy Traffic | Switch | روشن | ترافیک طعمه‌ای |

#### گروه Wormhole / Covert

| تیک / فیلد | نوع | پیش‌فرض | توضیح |
|------------|-----|---------|--------|
| Covert Channel (سوراخ) | Switch | روشن | |
| نوع سیگنال | Select | hybrid | مخفی کامل / نیمه‌مخفی / hybrid |
| Ephemeral Tunnels | Switch | روشن | |
| عمر هر تونل (ثانیه) | Number | 90 | 30–180 |
| حداکثر تونل همزمان | Number | 4 | |
| خودترمیمی | Switch | روشن | |

---

### ۲. حالت خودکار (Automatic) — منطق پر کردن فیلدها

| داده ورودی | منبع تقریبی در اندروید | پارامترهایی که پر می‌شوند |
|------------|------------------------|---------------------------|
| نوع اتصال (وای‌فای / موبایل / اترنت) | ConnectivityManager | شدت پایه، اولویت Morphing |
| اپراتور (همراه اول / ایرانسل / رایتل) | TelephonyManager MCC/MNC | Reality، Fragment، Double-hop در صورت نیاز |
| سرعت و پایداری | NetworkCapabilities | شدت، مقدار Junk، Padding |
| packet loss / jitter | آمار سبک | Adaptive Timing، کاهش Junk اگر loss بالا |
| الگوی ترافیک کاربر | آمار محلی سبک | وزن سرویس‌های Morph |
| سطح تقریبی DPI | تست‌های سبک داخلی | شدت پیشنهادی، Desync / Double-hop |
| نوع سیم‌کارت | TelephonyManager | تنظیمات موبایل‌محور |

**قوانین Automatic:**
1. همیشه Fragmentation + uTLS روشن.
2. موبایل + اپراتور ایرانی → Iranian Morphing با درصد بالا + Reality.
3. DPI سطح بالا → شدت ≥ 70 + Desync + امکان Double-hop.
4. packet loss بالا → کاهش Junk، افزایش Adaptive Timing.
5. کاربر فقط نوار شدت را جابه‌جا می‌کند (مگر قفل شدت).

---

## نوار شدت (Intensity)

| سطح | محدوده | تکنیک‌های اصلی |
|-----|--------|----------------|
| کم | 0–35% | Fragmentation پایه + TLS Mimicry + Iranian Morphing سبک |
| متوسط | 36–70% | + Reality + XTLS-Vision + Junk + Adaptive Timing |
| زیاد | 71–100% | + Double-hop + Covert + Decoy + Desync پیشرفته + Shape قوی |

---

## لایه‌های فنی

1. دستکاری بسته: Fragment، Fake TTL، Header، Desync، Out-of-order، Padding
2. استتار پروتکل: uTLS، Reality، Vision، Wrapping، Junk/Shape
3. استتار ایرانی: دیجیکالا/ترب/روبیکا/نشان/شاد + Steganography + Decoy
4. تونل پویا و کرم‌چاله: ephemeral، merge/split → سوراخ، خودترمیمی
5. هوش تطبیقی: تشخیص DPI، تنظیم خودکار، پیش‌بینی، مرگ خودخواسته

---

## UI کاشی بنتو

- کاشی GHOST MOD با آیکون شبح / موج محو
- ضربه کوتاه: روشن/خاموش
- ورود: تنظیمات کامل (دستی/خودکار + شدت)
- وضعیت زنده: «در حال استتار به روبیکا»، «تونل ephemeral فعال»، «شدت: متوسط»

---

## اعمال روی کل برنامه و دکمه اتصال

- GhostModManager سراسری
- GhostConnectInterceptor.onConnectPressed() قبل از شروع هر تونل
- GhostEngineInterceptor برای تزریق hints به Xray / sing-box / Aether
- GhostAwareVpnHooks برای به‌روزرسانی زنده VpnService

نتیجه: با روشن بودن GHOST، تمام تونل‌ها و ترافیک session اتصال تحت تأثیر قرار می‌گیرند.
