# GHOST MOD — وضعیت مرجع پروژه (شاخه اتر-هوشمند)

GHOST MOD یک لایه سیاست مشترک برای نشست VPN است. تنظیمات آن از AppSettings خوانده می‌شود و پیش از ساخت config هسته آماده می‌شود. اجرای واقعی هر قابلیت فقط از طریق آداپتور مخصوص همان هسته معتبر است.

## آداپتورهای واقعی و مستقل

- `XrayGhostAdapter`: Fragment outbound و uTLS fingerprint با پشتیبانی شرطی پروفایل
- `SingBoxGhostAdapter`: TLS fragment، record_fragment و uTLS با override محدود و حذف ویژگی‌های ممنوع در QUIC/Naive
- `AetherGhostAdapter`: MASQUE uTLS با allow-list fingerprint و Fragmentation فقط MASQUE/HTTP2
- آداپتورهای lifecycle-only مستقل برای OpenConnect، Psiphon، Tor، SSH، DNS Tunnel، MasterDNS و IKEv2؛ فقط profile را بدون تغییر عبور می‌دهند و گزارش عدم‌پشتیبانی ثبت می‌کنند
- `CrossChainGhostAdapter`: هر عضو را جداگانه به آداپتور موتور خودش تحویل می‌دهد
- `GhostCoreAdapterCatalog`: گزارش وضعیت از روی JSON/link تولیدشدهٔ Xray/SNI Spoof، sing-box و Aether، مستقل از تیک UI؛ Cross-chain هر عضو را جدا گزارش می‌کند
- وضعیت‌ها: CONFIGURED (در کانفیگ درج شده، نه اثبات اجرای سمت سرور)، CONDITIONAL، LIFECYCLE_ONLY، DELEGATED، NOT_SUPPORTED و UNKNOWN

## بخش‌های موجود
1. UI تنظیمات GHOST MOD: حالت خودکار/دستی، شدت، قفل شدت، Fragmentation، uTLS و سیاست‌های عملکرد/صف
2. ذخیره‌سازی تنظیمات و همگام‌سازی با GhostModManager
3. چرخه شروع/پایان نشست از GhostConnectInterceptor
4. آداپتور Xray: Fragment outbound و TLS fingerprint
5. آداپتور sing-box: TLS fragment، record_fragment و uTLS روی outboundهای سازگار
6. آداپتور Aether: fingerprint روی MASQUE و Fragmentation فقط روی MASQUE/HTTP2
7. Cross-chain: هر عضو از آداپتور مربوط به نوع خودش استفاده می‌کند
8. ماتریس وضعیت و محدودیت‌ها در `GHOST_ALL_CORES_STATUS.md`

## خارج از وضعیت اجرایی
Fake Packet، TTL manipulation، sequence/checksum manipulation، Desync، Decoy، Iranian Morphing، Covert Channel، Wormhole، Ephemeral Tunnel، Zero-Copy کرنل، eBPF/netfilter و FQ-CoDel کرنل در این شاخه به‌عنوان قابلیت اجرایی تأیید نشده‌اند. وجود schema، hint، FFI یا مدل Rust به معنی اتصال به مسیر واقعی بسته‌ها نیست.

## قانون محصول
- اگر GHOST خاموش است، config هسته باید بدون تغییر بماند.
- اگر GHOST روشن است، فقط آداپتورهای موجود و سازگار اجازه تغییر config دارند.
- برای هر هسته بدون آداپتور، وضعیت باید «چرخه نشست فقط» یا «پشتیبانی‌نشده» باشد.
- هیچ‌وقت از «همه قابلیت‌ها روی همه هسته‌ها فعال شد» استفاده نشود مگر پس از پیاده‌سازی و آزمون جداگانه همه آداپتورها.

برای جزئیات دقیق، `GHOST_ALL_CORES_STATUS.md` و `FINAL_CHECKLIST.md` مرجع‌اند.

## اتصال build اندروید

در `app/build.gradle.kts` کل درخت `ghost-mod/android/src/main/java` به source set اپ اضافه شده است؛ در نتیجه سورس Kotlin مربوط به GHOST MOD و GHOST ZX در build خود اپ کامپایل می‌شود. `zedcore.aar` همچنان dependency موتورهای native/Go است و از release پین‌شدهٔ `zedcore-r12` گرفته می‌شود؛ اسکریپت سازندهٔ AAR کلاس‌های Kotlin مربوط به GHOST را تولید نمی‌کند.

این اتصال source-set به‌تنهایی اثبات موفقیت build یا اجرای آداپتور روی دستگاه نیست. CI باید کامپایل را تأیید کند و هر آداپتور باید جداگانه با ترافیک آزمایشی end-to-end آزمایش شود. برای تغییرات در خود موتورهای Go، چرخهٔ انتشار AAR همچنان مستقل و لازم است.

## Aether Smart و پایداری

چرخهٔ Aether Smart شامل شناسایی شبکهٔ فیزیکی، block کردن captive portal و شبکهٔ unvalidated، سنجش محدود کیفیت، انتخاب پروفایل، پروب واقعی SOCKS، تطبیق مسیر و fallback است. گزارش runtime وضعیت TLS/Fragmentation از روی پروفایل واقعی Aether و در Xray/sing-box از روی JSON ساخته‌شده ثبت می‌شود. آخرین پروفایل موفق در پروب SOCKS ذخیره می‌شود و در شکست یک adaptation بعدی، پیش از fallbackهای دیگر برای همان جفت مسیر یک بار دوباره امتحان می‌شود.

پروب‌ها زمان دیواری و CPU-time فرایند اپ را ثبت می‌کنند. BatteryManager فقط وضعیت کل دستگاه را می‌خواند؛ این اعداد مصرف اختصاصی موتور Aether نیستند. اثبات نهایی مسیر TUN و انرژی موتور به ابزار تست مستقل و دستگاه واقعی نیاز دارد.
