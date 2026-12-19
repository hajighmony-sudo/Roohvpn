# چک‌لیست واقعی GHOST MOD — شاخه اتر-هوشمند

این چک‌لیست بین UI، سیاست پیکربندی، آداپتور موتور و اجرای واقعی تفکیک می‌کند. علامت ✓ فقط برای کاری است که کد آن در مخزن وجود دارد؛ اجرای موفق روی دستگاه یا CI باید جداگانه تأیید شود.

## انجام‌شده در کد
- [x] تنظیمات پایدار GHOST MOD در AppSettings و SettingsRepository
- [x] UI حالت خودکار/دستی، شدت، قفل شدت، Fragmentation، uTLS و گزینه‌های عملکرد
- [x] همگام‌سازی تنظیمات قبل از ساخت config هسته
- [x] اتصال چرخه شروع/پایان GHOST به نشست‌های VpnService-managed
- [x] آداپتور اختصاصی Xray برای Fragment outbound و TLS fingerprint
- [x] آداپتور اختصاصی sing-box برای TLS fragment / record_fragment / uTLS در outboundهای سازگار
- [x] آداپتور اختصاصی Aether برای fingerprint در MASQUE و Fragmentation در MASQUE/HTTP2
- [x] حفظ سیاست Aether در fallback و adaptation هوشمند
- [x] تست واحد مرزهای آداپتور Aether (تست نوشته شده؛ اجرای CI جداگانه لازم است)
- [x] آداپتورهای lifecycle-only مستقل برای OpenConnect، Psiphon، Tor، SSH، DNS Tunnel، MasterDNS و IKEv2 (عدم‌پشتیبانی شفاف)
- [x] آداپتور Cross-chain با واگذاری جداگانه به هر عضو
- [x] کاتالوگ وضعیت قابلیت براساس کانفیگ تولیدشده برای Xray/SNI Spoof، sing-box و Aether، مستقل از تیک UI
- [x] تفکیک وضعیت‌های CONFIGURED، CONDITIONAL، LIFECYCLE_ONLY، DELEGATED، NOT_SUPPORTED و UNKNOWN
- [x] تست واحد Parser کانفیگ Xray/SNI Spoof و sing-box به همراه آداپتورها، lifecycle-only، Cross-chain، Aether و ترتیب rollback اضافه شده (نتیجهٔ اجرا هنوز باید از CI دریافت شود)
- [x] ماتریس پشتیبانی و محدودیت هر هسته در GHOST_ALL_CORES_STATUS.md

## محدودیت‌های صریح
- [ ] افزودن قابلیت packet/TLS واقعی به آداپتور lifecycle-only OpenConnect
- [ ] افزودن قابلیت packet/TLS واقعی به آداپتور lifecycle-only Psiphon
- [ ] افزودن قابلیت packet/TLS واقعی به آداپتور lifecycle-only Tor
- [ ] افزودن قابلیت packet/TLS واقعی به آداپتور lifecycle-only SSH
- [ ] افزودن قابلیت packet/TLS واقعی به آداپتورهای lifecycle-only DNS Tunnel و MasterDNS
- [ ] پشتیبانی GHOST در IKEv2 سیستمی (مسیر Android VpnManager مستقل است)
- [ ] اتصال واقعی Zero-Copy به مسیر TUN/socket
- [ ] پیاده‌سازی صف‌بندی FQ-CoDel در userspace یا qdisc
- [ ] TCP_NODELAY و UDP batch I/O واقعی در همه موتورهای native
- [ ] موتور Native Fake Packet / TTL / sequence / checksum / Desync
- [ ] Decoy Traffic، Iranian Morphing، Covert Channel و Ephemeral Tunnel اجرایی
- [ ] اثبات end-to-end عبور ترافیک TUN برای هر هسته روی دستگاه واقعی

## اتصال Android و اعتبارسنجی build
- [x] افزودن کل `ghost-mod/android/src/main/java` به source set برنامه Android
- [x] افزودن dependency لازم برای `LocalBroadcastManager`
- [ ] تأیید کامپایل GHOST MOD و GHOST ZX در CI Android
- [ ] تأیید نبود duplicate class با AAR و همه ABIها در build نهایی
- [ ] آزمون واقعی آداپتورها روی دستگاه برای هر هستهٔ پشتیبانی‌شده

## Aether Smart
- [x] تشخیص underlay فیزیکی، وضعیت captive portal، اینترنت و اعتبارسنجی Android
- [x] ارزیابی، انتخاب و adaptation بر اساس quality snapshot محدود و تکرارپذیر
- [x] آزمون SOCKS data-plane با HTTP status و latency
- [x] انتظار برای شبکهٔ validated پیش از fallback/adaptation
- [x] ثبت آخرین مسیر SOCKS-verified و rollback یک‌بار به‌ازای هر جفت مسیر شکست/بازگشت
- [x] ثبت زمان پروب، CPU-time فرایند اپ و snapshot باتری کل دستگاه (نه مصرف اختصاصی Aether)
- [ ] اثبات end-to-end عبور اپ آزمایشی از TUN روی دستگاه واقعی
- [ ] اندازه‌گیری انرژی و CPU اختصاصی child process موتور Aether با ابزار پروفایلینگ دستگاه

## معیار انتشار
- [ ] CI اندروید سبز
- [ ] اجرای موفق تست‌های واحد Xray، sing-box، lifecycle-only، Cross-chain، Aether و rollback در CI
- [ ] تست میدانی همه هسته‌ها با برنامه آزمایشی مستقل
- [ ] سنجش باتری، مصرف داده، پایداری و latency
- [ ] تأیید وضعیت runtime آداپتور با ترافیک مستقل روی دستگاه واقعی؛ ماتریس استاتیک به‌تنهایی اثبات اجرا نیست
