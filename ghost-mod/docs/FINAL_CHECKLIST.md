# چک‌لیست تکمیل Aether و GHOST MOD

## ثبت کد در شاخه
- [x] کد Aether Core Manager، parser، scanner، route selector، SOCKS readiness و recovery در شاخه موجود است.
- [x] مسیر اصلی اپ از StartPlanner به آداپتور اختصاصی Xray، sing-box و Aether می‌رسد.
- [x] ZedVpnService شناسهٔ هستهٔ انتخاب‌شده را به GHOST می‌دهد؛ اعضای Cross-chain جداگانه ثبت می‌شوند.
- [x] ماتریس پشتیبانی GHOST بین CONFIGURED، CONDITIONAL، LIFECYCLE_ONLY، DELEGATED، NOT_SUPPORTED و UNKNOWN تفکیک دارد.
- [x] Aether GHOST فقط MASQUE/H2 Fragment و TLS fingerprintهای پذیرفته‌شده را اعمال می‌کند.
- [x] تنظیمات نامرتبط TLS به WireGuard خالص تزریق نمی‌شوند.
- [x] Cellular دیگر به‌عنوان کشور/منطقهٔ ایران تفسیر نمی‌شود؛ SNI منطقه‌ای فقط با ترجیح صریح.
- [x] DPI Yab به‌عنوان بررسی کیفیت شبکه گزارش می‌شود، نه تشخیص قطعی DPI.
- [x] خطای HTTP یا timeout باعث ارتقای خودکار لایه یا شدت GHOST نمی‌شود.
- [x] فیلدهای Fake Packet، Desync، Decoy، Morph، Dual Path، Zero-Copy و FQ-CoDel به‌عنوان قابلیت اجراشده گزارش نمی‌شوند.
- [x] تست‌های واحد برای نتیجهٔ inconclusive در DPI detector اضافه شده‌اند.
- [x] تست‌های واحد Aether برای عدم استنتاج منطقه از نوع شبکه به‌روزرسانی شده‌اند.

## هنوز باید در CI / دستگاه اجرا شود
- [ ] اجرای ./gradlew test برای ماژول‌های app و shared.
- [ ] اجرای assemble/release برای Android و ABIهای هدف.
- [ ] ساخت و بسته‌بندی native Aether برای ABIهای پشتیبانی‌شده.
- [ ] اجرای تست واقعی Aether: start، SOCKS readiness، قطع شبکه، recovery و fallback.
- [ ] تست جداگانه Xray، sing-box، WireGuard، Psiphon، Tor، SSH و Cross-chain.
- [ ] تست برنامهٔ مستقل داخل per-app VPN برای اثبات عبور داده از TUN.
- [ ] بررسی مصرف باتری و دیتا با ابزار اندازه‌گیری دستگاه؛ نه استنتاج از شمارندهٔ کلی.
- [ ] بازبینی UI نهایی تا هیچ قابلیت غیرپیاده‌سازی‌شده به‌صورت فعال نمایش داده نشود.

## یادداشت
ConnectPipeline ابزار legacy است و مسیر اصلی دکمهٔ اتصال نیست؛ بنابراین این چک‌لیست آن را به‌عنوان شرط اتصال اپ در نظر نمی‌گیرد. سبز شدن build و آزمون end-to-end پیش‌شرط ادعای تکمیل نهایی است.
