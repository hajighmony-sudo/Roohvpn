# وضعیت اجرایی GHOST MOD و هستهٔ Aether

این سند وضعیت واقعی کد را توضیح می‌دهد. **GHOST یک سیاست نشست مشترک است، نه یک موتور جادویی که همهٔ تکنیک‌ها را روی تمام پروتکل‌ها اجرا کند.** هر قابلیت فقط وقتی فعال‌شده محسوب می‌شود که آداپتور همان هسته آن را در پروفایل/کانفیگ سازگار بنویسد و آزمون مربوط آن را تأیید کند.

## ۱. مسیر واقعی اتصال

مسیر اصلی اپ از StartPlanner شروع می‌شود:
1. تنظیمات GHOST خوانده و نشست آماده می‌شود.
2. آداپتور مختص موتور انتخاب‌شده فراخوانی می‌شود.
3. برای Aether، AetherGhostAdapter روی AetherProfile واقعی اعمال می‌شود.
4. برای Xray و sing-box، builderهای همان موتور گزینه‌های سازگار را می‌سازند.
5. GhostCoreAdapterCatalog کانفیگ تولیدشده را بررسی می‌کند و سطح پشتیبانی را گزارش می‌دهد.
6. ZedVpnService هنگام آغاز تونل شناسهٔ هستهٔ انتخاب‌شده را به GhostConnectInterceptor می‌دهد؛ در Cross-chain دو عضو مستقل ثبت می‌شوند.

ConnectPipeline یک helper قدیمی در ماژول GHOST است و مسیر اصلی دکمهٔ اتصال اپ نیست. مسیر اصلی از StartPlanner و ZedVpnService عبور می‌کند.

## ۲. ماتریس قابلیت‌های واقعی

| هسته | قابلیت‌های قابل تنظیم از GHOST | محدودیت |
|---|---|---|
| Xray | TLS fragmentation و uTLS روی outboundهای سازگار | Reality/Vision متعلق به پروفایل اصلی است؛ GHOST آن را به‌زور ایجاد نمی‌کند. |
| SNI Spoof | همان مسیر builder Xray، در صورت سازگاری پروفایل | ساخت بستهٔ جعلی، TTL و Desync در این مسیر وجود ندارد. |
| sing-box | Fragment و uTLS روی outboundهای TLS سازگار | روی QUIC/Naive و مسیرهای نامرتبط به‌صورت عمومی اعمال نمی‌شود. |
| Aether / Aether Smart | Fragmentation روی MASQUE/H2 و presetهای TLS fingerprint مورد قبول CLI | WireGuard خالص گزینهٔ TLS دریافت نمی‌کند؛ preset ناشناخته جایگزین نمی‌شود. |
| Cross-chain | هر عضو جداگانه به آداپتور مربوط خودش سپرده می‌شود | خود wrapper قابلیت مشترک جدیدی اضافه نمی‌کند. |
| WireGuard / AmneziaWG | وضعیت نشست و metadata | TLS Fragment/uTLS، Zero-Copy و صف کرنل از این پل عمومی فعال نمی‌شوند. |
| OpenConnect، Psiphon، Tor، SSH، DNS Tunnel، MasterDNS | lifecycle نشست و گزارش روشن/خاموش | تغییرات عمومی packet/TLS به این هسته‌ها تزریق نمی‌شود. |
| IKEv2 سیستمی | گزارش عدم پشتیبانی | خارج از مسیر کنترل کامل VpnService اپ است. |
| هسته ناشناخته | وضعیت UNKNOWN | از نام هسته هیچ قابلیتی حدس زده نمی‌شود. |

سطوح گزارش:
- CONFIGURED: گزینه در کانفیگ نهایی موتور ثبت شده است؛ هنوز تضمین موفقیت handshake یا عبور ترافیک نیست.
- CONDITIONAL: درخواست قابلیت وجود دارد، اما فقط برخی outboundها/پروفایل‌ها آن را پشتیبانی می‌کنند.
- LIFECYCLE_ONLY: فقط چرخهٔ اتصال و metadata نشست.
- DELEGATED: Cross-chain؛ هر عضو جداگانه بررسی می‌شود.
- NOT_SUPPORTED: مسیر موردنظر در این معماری پشتیبانی نمی‌شود.
- UNKNOWN: نوع هسته مشخص نیست.

GhostMultiCoreBridge صرفاً metadata می‌سازد و دیگر با دیدن نام یک کلید، قابلیت را CONFIGURED اعلام نمی‌کند. گزارش نهایی هر قابلیت باید از کانفیگ تولیدشده و GhostCoreAdapterCatalog خوانده شود.

## ۳. مواردی که هنوز پیاده‌سازی اجرایی ندارند

این گزینه‌ها نباید در UI یا Log به‌عنوان قابلیت فعال معرفی شوند:
- Fake Packet، TTL manipulation، دست‌کاری sequence/checksum و TCP desynchronization
- Decoy traffic، جعل الگوی برنامه‌ها و Iranian Morphing
- Dual Path Race واقعی و انتخاب برندهٔ handshake
- Double Hop عمومی خارج از مسیر carrier داخلی Aether
- تشخیص قطعی نوع DPI، Active Probing، SNI Blocking یا Traffic Shaping
- ICMP Ping واقعی و IP packet-loss در سطح شبکه
- Kernel Zero-Copy، MSG_ZEROCOPY، splice/tee، eBPF/netfilter
- FQ-CoDel کرنل یا زمان‌بند صف کامل userspace برای همهٔ هسته‌ها

وجود گزینه در تنظیمات، کاتالوگ قدیمی، مدل داده یا یک Map، به معنی اجرای آن در مسیر شبکه نیست. GhostTechniqueCatalog اکنون فقط Fragment پایه و uTLS را به‌عنوان قابلیت آداپتورمحور قابل‌اقدام نشان می‌دهد؛ بقیه موارد در فهرست پشتیبانی‌نشده باقی می‌مانند.

## ۴. Aether — اجزای موجود

کد Android پروژه شامل کنترل‌کننده/مدیر هسته، parser پروفایل، شناسه و پورت‌ها، scanner، route selector، آزمون تأخیر، مدیریت underlay، relay مربوط به SOCKS/UDP، TLS fingerprint و recovery ledger است. AetherCoreManager چرخهٔ پردازش native و مدیریت سرویس‌های داخلی Aether را انجام می‌دهد.

Aether Smart از NetworkCapabilities و LinkProperties برای نوع اتصال، validation، ظرفیت تخمینی لینک و وجود IPv4/IPv6 استفاده می‌کند. نوع شبکهٔ Cellular به‌تنهایی کشور، اپراتور یا منطقهٔ SNI را مشخص نمی‌کند؛ به همین دلیل انتخاب منطقه‌ای SNI دیگر از روی موبایل/roaming حدس زده نمی‌شود. کاندیداهای global پیش‌فرض‌اند و مجموعهٔ منطقه‌ای فقط با ترجیح صریح قابل انتخاب است.

پروفایل Smart، محدودیت‌های اینترنت تأییدنشده و captive portal را بررسی می‌کند. مسیر آماده‌بودن SOCKS یک درخواست HTTP را از SOCKS محلی عبور می‌دهد؛ این آزمون، عبور ترافیک تمام برنامه‌ها از TUN را ثابت نمی‌کند.

## ۵. DPI یاب و سلامت شبکه

DpiYabEngine اکنون سنجه‌های DNS، زمان اتصال TCP، پاسخ HTTPS، مشخصات کلی اتصال، IPv4/IPv6، MTU و شمارندهٔ کلی دستگاه را گزارش می‌کند. زمان TCP اتصال، ICMP RTT نیست؛ پراکندگی زمان چند مقصد نیز packet jitter نیست. TrafficStats مصرف اختصاصی Aether یا یک برنامه را جدا نمی‌کند.

GhostDpiDetector با چند درخواست HTTP نمی‌تواند SNI blocking، TLS fingerprint rejection، Active Probing یا نبود DPI را اثبات کند. نتیجه در این حالت INCONCLUSIVE باقی می‌ماند و خطا فقط به‌صورت ناهنجاری دسترسی HTTP گزارش می‌شود. از این امتیاز برای بالا بردن خودکار شدت GHOST استفاده نمی‌شود.

## ۶. وضعیت اعتبارسنجی

- تست‌های واحد Aether و GHOST در مخزن موجودند و برای رفتار جدید آزمون‌های تکمیلی اضافه شده‌اند.
- این تغییرات هنوز به معنی سبز شدن CI، ساخت موفق APK/native binaries یا تأیید دستگاه واقعی نیستند.
- معیار انتشار: اجرای Gradle tests، ساخت Android برای ABIهای پشتیبانی‌شده، آزمون end-to-end هر هسته، بررسی قطع/بازگشت مسیر، و آزمون برنامهٔ مستقل درون TUN.
