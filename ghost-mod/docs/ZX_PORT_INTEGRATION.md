# پورت از ZX VPN: GHOST + فلاشر (فقط افزودنی)

هیچ فایل موجودی تغییر نکرده. فقط فایل جدید اضافه شده:

- `ghost-mod/android/.../ghost/zx/*` : نردبان ۶ لایه DPI، پروفایل‌های iran_mobile / iran_home / russia / china، استراتژی‌ها، تشخیص DPI، سلامت DNS، اسکن کشور، پیشنهاد خروج، برنامه‌ی ترافیک پوششی، محافظت محتوایی
- `ghost-mod/android/.../flasher/FlasherController.kt` : فلاشر (چراغ‌قوه)

## وضعیت
- ghost-mod داخل settings.gradle.kts نیست، پس این کدها فعلاً کامپایل نمی‌شوند. کامپایل و تست نشده‌اند.
- فلاشر تا وقتی به سرویس VPN و صفحه تنظیمات وصل نشود در اپ دیده نمی‌شود.

## اتصال فلاشر (دو تغییر کوچک در فایل‌های موجود)
۱) سرویس VPN (`ZedVpnService`، فایل بزرگ؛ نام و خطوط را در شاخه خودتان چک کنید):
   - شروع تونل: `flasher.onTunnelStarting()`
   - هر بار که شمارنده ترافیک به‌روز می‌شود (از thread پس‌زمینه): `flasher.onTrafficObserved(down, up)`
   - قطع دستی توسط کاربر (نه خطا): `flasher.playManualDisconnect()`
۲) «تنظیمات پیشرفته»: یک ردیف «فلاشر» که از `FlasherPrefs(context).load()/save()` بخواند و بنویسد. مقادیر پیش‌فرض و بازه‌ها در `FlasherConfig` است.

## اتصال GHOST
`GhostZxStatusManager` مستقل از `GhostModManager` است. اگر خواستید: `onEnabled(profileId)` / `onDisabled()` را کنار `GhostModManager.setEnabled` صدا بزنید. خروجی `buildEngineHints()` فقط اطلاعاتی است.

## هشدارهای صادقانه
- تشخیص DPI یک heuristic است. اگر سایت‌های پروب خودشان فیلتر باشند، نتیجه بدبینانه می‌شود.
- این کد بسته‌ی خام TCP تزریق نمی‌کند؛ `desync_mode` و `fake_packets` فقط hint هستند و به یک ماژول native واقعی نیاز دارند.
- ترافیک پوششی روی دیتای موبایل مصرف دارد.
- `GhostZxContentGuard.rules` شامل چند DoH عمومی هم هست؛ فقط وقتی کاربر محافظت محتوایی را روشن کرد اعمال شود.
