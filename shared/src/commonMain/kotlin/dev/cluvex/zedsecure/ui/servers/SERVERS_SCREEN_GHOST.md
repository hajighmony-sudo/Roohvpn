# ServersScreen + GHOST MOD (اتر-هوشمند)

## فایل‌های UI
- `ServersScreen.kt` — بدون تغییر. همان صدای `GhostServersBanner`.
- `ServersScreenGhostExtras.kt` — بنر GHOST، فیلتر ضد DPI، badge، EmptyState، و وضعیت زنده.

## موتور (فقط پکیج ghost)
`shared/src/commonMain/kotlin/dev/cluvex/zedsecure/core/ghost/`

- `GhostModHub` — ورودی UI: `enable` / `testDpi` / `scanCountries` / `checkDns` / `snapshot`
- `GhostStatusManager` — نردبان + auto-tune ۳۰–۶۰ ثانیه
- `GhostDpiDetector` — probe چندفروشنده، بدون Cloudflare
- `GhostCountryNetProbe` + `GhostExitAdvisor` — تأخیر و پهنای باند تقریبی کشورها
- `GhostDnsHealth` — resolver سیستم
- `GhostStealthKit` + `GhostLayerProfiles` — iran_mobile / iran_home / russia / china / auto / custom
- `GhostNet` — expect در common، actual در `jvmMain`

آرشیو کامل گفتگو (چه ساخته شد، چه نشد، چه بعدا می‌آید): `docs/GHOST_MODE_CHAT_ARCHIVE.md`

## داخل بنر
وقتی GHOST روشن است همان بنر نشان می‌دهد:
- سطح DPI (نیست / کم / متوسط / سنگین / فوق‌سنگین) با رنگ سبز / زرد / قرمز
- لایهٔ فعال و زمان به وقت ایران
- دکمه‌ها: تست DPI، اسکن کشور، DNS

## هنوز عمداً نیست
- inject هینت به کانفیگ زندهٔ Xray / sing-box / Aether
- desync واقعی سطح پکت
- نمودار بایت قبل/بعد
- وصل خودکار کشور خروج به انتخاب سرور
