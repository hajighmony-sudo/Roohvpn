# وضعیت واقعی GHOST MOD در تمام هسته‌های ROOHVPN

این سند مرجع اجرای GHOST MOD است. «تنظیم‌شده»، «به هسته تحویل داده‌شده» و «واقعاً توسط موتور اجراشده» سه وضعیت متفاوت‌اند. فقط قابلیت‌هایی که آداپتورشان در مسیر ساخت تنظیمات یا مسیر داده وجود دارد، اجراشده محسوب می‌شوند.

## تنظیمات و چرخه نشست

- تنظیمات GHOST MOD در `AppSettings` نگهداری و در `SettingsRepository` پایدار می‌شوند.
- صفحه GHOST MOD شامل فعال‌سازی، حالت دستی/خودکار، شدت، قفل شدت، Fragmentation، uTLS fingerprint و سیاست‌های عملکرد/صف است.
- `StartPlanner` پیش از ساخت تنظیمات هسته، تنظیمات GHOST را همگام و تحلیل خودکار را اجرا می‌کند.
- `GhostConnectInterceptor` در آغاز نشست و هنگام قطع نشست فراخوانی می‌شود.
- GHOST ZX جداگانه است و جایگزین GHOST MOD نیست.

## ماتریس آداپتورهای واقعی

| هسته / مسیر | Fragmentation | uTLS fingerprint | سایر قابلیت‌های GHOST | وضعیت |
|---|---|---|---|---|
| Xray | از مسیر Fragment outbound خود Xray، با تنظیمات موجود کاربر | روی TLS/Reality با اعتبارسنجی fingerprint | TTL/Fake Packet/Desync/Decoy/Covert پیاده‌سازی نشده | آداپتور محدود |
| SNI Spoof | همان Xray builder، در صورت سازگاری پروفایل | همان Xray builder | جعل بسته و دست‌کاری TCP وجود ندارد | آداپتور محدود |
| sing-box | از `SingBoxTuning.apply` روی outboundهای TLS سازگار؛ برای QUIC/Naive اعمال نمی‌شود | روی outboundهای TLS سازگار | TTL/Fake Packet/Desync/Decoy/Covert پیاده‌سازی نشده | آداپتور محدود |
| Aether / Aether Smart | فقط مسیر MASQUE روی HTTP/2؛ در صورت نیاز GHOST به H2 تغییر می‌کند | فقط presetهای شناخته‌شده در CLI همان Aether (`chrome`، `chrome-120`، `firefox`، `semi-python`، `go`) اعمال می‌شوند؛ preset ناشناخته تنظیم واردشده را جایگزین نمی‌کند | WireGuard خالص آداپتور TLS ندارد؛ Fake Packet/Desync/Decoy وجود ندارد | آداپتور محدود |
| Cross-chain | برای هر عضو، آداپتور همان موتور اجرا می‌شود | برای هر عضو Xray، sing-box یا Aether فقط طبق محدودیت همان آداپتور | wrapper زنجیره تنظیم عمومی تزریق نمی‌کند | واگذاری مستقل به آداپتور هر عضو |
| OpenConnect | آداپتور ندارد | آداپتور ندارد | فقط چرخه نشست سرویس | چرخه نشست |
| Psiphon | آداپتور ندارد | آداپتور ندارد | فقط چرخه نشست سرویس | چرخه نشست |
| Tor | آداپتور ندارد | آداپتور ندارد | فقط چرخه نشست سرویس | چرخه نشست |
| SSH | آداپتور ندارد | آداپتور ندارد | فقط چرخه نشست سرویس | چرخه نشست |
| DNS Tunnel / MasterDNS | آداپتور ندارد | آداپتور ندارد | فقط چرخه نشست سرویس | چرخه نشست |
| IKEv2 سیستمی | در مسیر VpnService نیست | آداپتور ندارد | کنترل آن توسط Android VpnManager انجام می‌شود | پشتیبانی نشده |

## آداپتورهای مستقل و آزمون‌پذیر

در `app/src/main/java/dev/cluvex/zedsecure/core/GhostCoreAdapters.kt` آداپتورهای `XrayGhostAdapter` و `SingBoxGhostAdapter` تنظیمات واقعی موتور را می‌سازند؛ `AetherGhostAdapter` در بستهٔ Aether است. برای OpenConnect، Psiphon، Tor، SSH، DNS Tunnel، MasterDNS و IKEv2 نیز کلاس‌های مستقل lifecycle-only تعریف شده‌اند. این کلاس‌ها عمداً profile را بدون تغییر برمی‌گردانند و گزارش عدم‌پشتیبانی می‌دهند؛ وجود کلاس به معنی پشتیبانی packet/TLS نیست. `CrossChainGhostAdapter` هر عضو را مستقل به سازندهٔ کانفیگ همان عضو تحویل می‌دهد.

`GhostCoreAdapterCatalog` وضعیت را از روی کانفیگ تولیدشده نیز می‌خواند: `CONFIGURED` یعنی گزینه واقعاً در JSON/link فعلی درج شده؛ `CONDITIONAL` یعنی هسته از آن پشتیبانی می‌کند اما در کانفیگ فعلی فعال نیست؛ `LIFECYCLE_ONLY` یعنی فقط شروع/پایان نشست؛ `DELEGATED` یعنی Cross-chain به هر عضو واگذار کرده؛ `NOT_SUPPORTED` یعنی در این مسیر پشتیبانی نمی‌شود؛ `UNKNOWN` یعنی نوع هسته ناشناخته است. Parser برای Xray/SNI Spoof، sing-box و Aether به‌صورت جداگانه تست واحد دارد. `ZedVpnService` در آغاز تونل و برای اعضای Cross-chain گزارش کانفیگ واقعی را در LogBus ثبت می‌کند. `CONFIGURED` اثبات پذیرش سمت سرور یا عبور موفق ترافیک نیست؛ آن دو به آزمون end-to-end نیاز دارند. صفحه تنظیمات نیز ماتریس ثابت محدودیت هر هسته را نشان می‌دهد.

## قابلیت‌هایی که هنوز اجرا نشده‌اند

این موارد در این نسخه نباید فعال، پشتیبانی‌شده یا اجراشده معرفی شوند:

- Fake Packet، TTL manipulation، sequence/checksum manipulation و TCP desynchronization
- ترافیک Decoy یا Morphing شبیه برنامه‌های دیگر
- Covert Channel، Wormhole، تقسیم/ادغام تونل و Ephemeral Tunnels
- تشخیص قطعی نوع DPI یا Traffic Shaping
- Packet Loss واقعی لایه IP و ICMP Ping واقعی
- Zero-Copy کرنل، `MSG_ZEROCOPY`، `splice/tee` و eBPF/netfilter
- FQ-CoDel واقعی در کرنل یا زمان‌بند صف کامل userspace
- اعمال سراسری TCP_NODELAY، UDP batching و drop policy به همه موتورهای بومی

وجود فیلد در UI یا `GhostModConfig`، خروجی `EngineHints`، فایل FFI یا انتخاب سطح در Rust به‌تنهایی به معنی وجود مسیر اجرایی native نیست. در این مخزن، این گزینه‌ها نباید به‌عنوان قابلیت عملیاتی گزارش شوند. برای هسته‌های lifecycle-only، وضعیت با `LIFECYCLE_ONLY` نمایش داده می‌شود تا با هسته ناشناخته یا مسیر کاملاً خارج از پشتیبانی اشتباه نشود.

## Aether Smart — مرزهای آزمون

- کیفیت شبکه فیزیکی با `NetworkCapabilities` و `LinkProperties` ارزیابی می‌شود.
- TCP Connect، jitter نمونه‌های TCP، DNS resolve، HTTPS/TLS و دسترسی IPv4/IPv6 سنجه‌های تقریبی‌اند؛ ICMP Ping یا IP Packet Loss نیستند.
- `TunnelReadiness.verifyDetailed` یک درخواست HTTP واقعی از SOCKS محلی عبور می‌دهد و status code و زمان پاسخ را در وضعیت runtime گزارش می‌کند؛ این آزمون، مسیر SOCKS/Aether تا مقصد را بررسی می‌کند.
- شروع و fallback فقط با شبکهٔ فیزیکی دارای `NET_CAPABILITY_VALIDATED` انجام می‌شود؛ شبکهٔ unvalidated یا captive portal در وضعیت انتظار باقی می‌ماند.
- پس از عبور موفق از پروب SOCKS، پروفایل به‌عنوان آخرین مسیر تأییدشده ثبت می‌شود. در شکست adaptation بعدی، این مسیر ابتدا یک بار برای همان جفت مسیر شکست‌خورده/بازیابی امتحان می‌شود؛ سپس fallbackهای دیگر بررسی می‌شوند.
- زمان دیواری پروب و CPU-time فرایند اپ حین پروب ثبت می‌شود. این CPU-time، مصرف CPU فرایند باینری فرزند Aether نیست.
- BatteryManager ظرفیت، شمارنده شارژ و جریان متوسط کل دستگاه را می‌خواند؛ اختلاف شمارنده بین نمونه‌ها مصرف کل دستگاه است و سهم اختصاصی Aether را مشخص نمی‌کند.
- این آزمون به‌تنهایی عبور ترافیک برنامه‌های دیگر از TUN را ثابت نمی‌کند، چون UID سرویس از TUN مستثنا است.
- اثبات نهایی TUN باید با برنامه آزمایشی مستقل که در قواعد per-app داخل VPN قرار گرفته، روی دستگاه واقعی انجام شود.


## اتصال سورس Android به APK

در `app/build.gradle.kts` کل پوشهٔ `ghost-mod/android/src/main/java` به source set اپ اضافه شده است؛ بنابراین کلاس‌های Kotlin مربوط به GHOST MOD و GHOST ZX در کامپایل Android وارد می‌شوند. وابستگی `LocalBroadcastManager` نیز مستقیماً به تنظیمات Gradle اضافه شده است.

فایل `app/libs/zedcore.aar` همچنان از release پین‌شدهٔ `zedcore-r12` در `tools/cores.txt` دریافت می‌شود، اما طبق `scripts/build-zedcore.sh` این AAR برای binding موتورهای Go مانند Xray، sing-box، Psiphon و DNS Tunnel ساخته می‌شود؛ کلاس‌های Kotlin مربوط به GHOST MOD از آن AAR تأمین نمی‌شوند. بنابراین برای واردشدن سورس Kotlin GHOST به APK، انتشار AAR جدید لازم نیست.

با این حال، «واردشدن سورس به build» با «موفقیت کامپایل»، «اجراشدن قابلیت در موتور» و «تأیید روی دستگاه واقعی» یکی نیست. سبزشدن CI و آزمون end-to-end هر آداپتور همچنان شرط انتشار است.

## معیار پذیرش انتشار

- [ ] CI مربوط به Android و همه پیکربندی‌های پشتیبانی‌شده سبز باشد.
- [x] تست‌های واحد آداپتورهای Xray، sing-box، Aether و ماتریس lifecycle-only در سورس اضافه شده‌اند (اجرای CI جداگانه لازم است).
- [ ] روی دستگاه واقعی، هر هسته جداگانه با ترافیک آزمایشی و بدون داده ساختگی بررسی شود.
- [x] منطق rollback آخرین پروفایل Aether Smart با جلوگیری از تلاش تکراری در هر جفت مسیر، به سورس اضافه شده است؛ آزمون روی دستگاه واقعی همچنان لازم است.
- [ ] مسیرهای failover و قطع شبکه، عدم پشتیبانی آداپتور و برگشت به تنظیمات اصلی را روی دستگاه آزمایش کنند.
- [x] زمان اجرای پروب، CPU-time فرایند اپ و snapshot باتری/شارژ کل دستگاه به تشخیص Aether Smart افزوده شده است؛ این داده‌ها مصرف انرژی مختص Aether را ثابت نمی‌کنند.
- [ ] مصرف انرژی اختصاصی موتور Aether و مصرف دادهٔ پروب‌ها با ابزارهای دستگاه/آزمایش میدانی سنجیده شود.
- [x] ماتریس تنظیمات، گزارش تولیدشدهٔ Xray/SNI، sing-box و Aether و گزارش جداگانه اعضای Cross-chain در زمان شروع ثبت می‌شود؛ وضعیت اجرای موفق واقعی همچنان باید با پروب end-to-end دستگاه تأیید شود.
