# چک‌لیست واقعی GHOST MOD — شاخه اتر-هوشمند

این چک‌لیست بین UI، سیاست پیکربندی، آداپتور موتور و اجرای واقعی تفکیک می‌کند. علامت ✓ فقط برای کاری است که کد آن در مخزن وجود دارد؛ اجرای موفق روی دستگاه یا CI باید جداگانه تأیید شود.

## انجام‌شده در کد
- [x] تنظیمات پایدار GHOST MOD در AppSettings و SettingsRepository
- [x] UI حالت خودکار/دستی، شدت، قفل شدت، Fragmentation، uTLS و گزینه‌های عملکرد
- [x] همگام‌سازی تنظیمات قبل از ساخت config هسته
- [x] اتصال چرخه شروع/پایان GHOST به نشست‌های VpnService-managed
- [x] آداپتور Xray برای Fragment outbound و TLS fingerprint
- [x] آداپتور sing-box برای TLS fragment / record_fragment / uTLS در outboundهای سازگار
- [x] آداپتور Aether برای fingerprint در MASQUE و Fragmentation در MASQUE/HTTP2
- [x] حفظ سیاست Aether در fallback و adaptation هوشمند
- [x] تست واحد مرزهای آداپتور Aether (تست نوشته شده؛ اجرای CI جداگانه لازم است)
- [x] ماتریس پشتیبانی و محدودیت هر هسته در GHOST_ALL_CORES_STATUS.md

## محدودیت‌های صریح
- [ ] آداپتور اجرایی GHOST برای OpenConnect
- [ ] آداپتور اجرایی GHOST برای Psiphon
- [ ] آداپتور اجرایی GHOST برای Tor
- [ ] آداپتور اجرایی GHOST برای SSH
- [ ] آداپتور اجرایی GHOST برای DNS Tunnel و MasterDNS
- [ ] پشتیبانی GHOST در IKEv2 سیستمی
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

## معیار انتشار
- [ ] CI اندروید سبز
- [ ] تست‌های واحد Xray و sing-box adapter اضافه و اجرا شوند
- [ ] تست میدانی همه هسته‌ها با برنامه آزمایشی مستقل
- [ ] سنجش باتری، مصرف داده، پایداری و latency
- [ ] UI وضعیت واقعی هر آداپتور را نشان دهد؛ نه فقط مقدار تنظیمات را
