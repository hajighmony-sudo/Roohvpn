# Aether Smart — مشخصات فنی قابل اتکا

## اصل تصمیم‌گیری

Aether Smart از وضعیت فیزیکی شبکه برای انتخاب یک پروفایل محافظه‌کار و قابل بازیابی استفاده می‌کند؛ نه برای حدس‌زدن کشور، اپراتور یا نوع DPI.

منابع مجاز این تصمیم:
- نوع اتصال Android: Wi-Fi، Cellular، Ethernet یا سایر
- اینترنت موجود/تأییدشده و captive portal
- metered و roaming به‌صورت capability سطح شبکه
- downstream/upstream تخمینی Android
- IPv4/IPv6 و نتیجهٔ آزمون واقعی مسیر SOCKS

این ماژول برای این تصمیم به شماره تلفن، IMSI، ICCID، شناسه سیم‌کارت، مخاطبین یا موقعیت مکانی نیاز ندارد. Cellular به معنی ایران نیست.

## مسیر پروفایل و اتصال

1. AetherSmartAdvisor.assess() وضعیت شبکه را از NetworkCapabilities ارزیابی می‌کند.
2. startBlockReason() در نبود اینترنت، captive portal یا شبکهٔ هنوز تأییدنشده، شروع را متوقف می‌کند.
3. createProfile() پروفایل Aether را بر اساس شرایط لینک و runtime carrierهای داخلی موجود انتخاب می‌کند.
4. AetherCoreManager پردازش native، پورت محلی و lifecycle سرویس‌های داخلی Aether را مدیریت می‌کند.
5. Scanner و RouteSelector مسیرهای قابل‌استفاده را بررسی می‌کنند.
6. TunnelReadiness یک درخواست HTTP از SOCKS محلی عبور می‌دهد.
7. آخرین مسیر تأییدشده در recovery ledger نگهداری می‌شود تا هنگام شکست مسیر فعلی، fallback تکراری یا ناسازگار انتخاب نشود.

آزمون SOCKS محلی معادل آزمون عبور ترافیک همهٔ برنامه‌ها از TUN نیست. برای پذیرش نهایی، یک برنامهٔ آزمایشی مستقل باید از مسیر per-app VPN عبور داده شود.

## GHOST در Aether

AetherGhostAdapter فقط گزینه‌هایی را تغییر می‌دهد که CLI همان نسخهٔ Aether می‌شناسد:
- Fragmentation برای پروفایل MASQUE در مسیر HTTP/2
- TLS fingerprint از presetهای شناخته‌شده و پشتیبانی‌شده در CLI

برای WireGuard خالص، گزینه‌های TLS/Fragment/uTLS تزریق نمی‌شوند. fingerprint ناشناخته نیز fingerprint اصلی پروفایل را جایگزین نمی‌کند. GHOST عمومی در Aether به‌معنی اجرای Fake Packet، TTL، Desync، Decoy، traffic morphing، Dual-Path Race یا Zero-Copy نیست.

## انتخاب SNI و منطقه

نوع اتصال، metered بودن یا roaming موقعیت جغرافیایی کاربر را تعیین نمی‌کند. کاندیداهای عمومی/بین‌المللی ترتیب پیش‌فرض را دارند. دامنه‌های منطقه‌ای در pool باقی می‌مانند، اما فقط در صورت انتخاب صریح منطقه/ترجیح کاربر باید اولویت بگیرند. نام میزبان به‌تنهایی تضمین نمی‌کند که مقصد، gateway یا MASQUE را بپذیرد؛ Scanner و آزمون readiness مرجع نهایی‌اند.

## DPI Yab

DPI Yab در نسخهٔ فعلی ابزار بررسی کیفیت دسترسی شبکه است:
- DNS resolution
- TCP connect time
- HTTPS reachability/status
- NetworkCapabilities و LinkProperties کلی
- IPv4/IPv6 و MTU
- شمارندهٔ کلی دریافت/ارسال دستگاه

این داده‌ها ICMP ping، IP packet-loss یا تشخیص نوع DPI نیستند. Timeout ممکن است از DNS، مسیر، سرور، TLS، captive portal یا مشکل موقتی ناشی شود. بنابراین DPI Yab شدت خودکار GHOST یا روش ضد DPI تعیین نمی‌کند.

## قابلیت‌هایی که نباید آماده معرفی شوند

در مسیر فعلی Aether/GHOST، این گزینه‌ها عملیاتی محسوب نمی‌شوند:
- Fake packet و TCP desynchronization
- جعل ترافیک برنامه‌های ایرانی یا CDN
- Domain fronting عمومی
- Dual Path Race موازی
- FQ-CoDel و kernel zero-copy
- IP packet-loss و ICMP ping واقعی
- تشخیص قطعی SNI blocking یا Active Probing

این موارد تا زمانی که builder/native adapter واقعی و تست end-to-end نداشته باشند، صرفاً ایده یا مدل برنامه‌ریزی‌اند؛ نه قابلیت قابل استفاده.

## تست و انتشار

تست‌های Aether profile, parser, adapter, route/recovery و SNI pool باید روی CI اجرا شوند. همچنین لازم است ساخت Android و native binary برای هر ABI و آزمون واقعی با شبکه‌های Wi-Fi، cellular، metered، roaming، captive portal و قطع/وصل مسیر انجام شود. تا پیش از سبزشدن build و پذیرش دستگاه واقعی، این شاخه را «آماده انتشار نهایی» تلقی نکنید.
