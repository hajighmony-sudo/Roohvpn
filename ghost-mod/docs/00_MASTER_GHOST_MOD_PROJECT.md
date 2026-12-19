# GHOST MOD — وضعیت مرجع پروژه (شاخه اتر-هوشمند)

GHOST MOD یک لایه سیاست مشترک برای نشست VPN است. تنظیمات آن از AppSettings خوانده می‌شود و پیش از ساخت config هسته آماده می‌شود. اجرای واقعی هر قابلیت فقط از طریق آداپتور مخصوص همان هسته معتبر است.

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

## مرز build اندروید

سورس GHOST MOD در این شاخه و کد باینری مورد استفادهٔ اپ باید هم‌نسخه باشند. اپ در `app/build.gradle.kts`، `app/libs/zedcore.aar` را مصرف می‌کند و `tools/get-cores.sh` آن را از release پین‌شدهٔ `zedcore` در `tools/cores.txt` می‌گیرد؛ در حال حاضر pin روی `zedcore-r12` است. Gradle اپ فقط سورس GHOST ZX را به source set اضافه می‌کند و کل درخت `ghost-mod/android` را کامپایل نمی‌کند.

بنابراین اصلاح کلاس‌های GHOST MOD در این درخت، تا زمان ادغام در سورس سازندهٔ zedcore و انتشار AAR جدید با checksum و تغییر pin، وارد APK نمی‌شود. این مرز باید در تمام گزارش‌های پیشرفت و انتشار شفاف بماند.
