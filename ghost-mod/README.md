# GHOST MOD for Roohvpn / اتر-هوشمند

موتور ضد DPI هوشمند با اعمال خودکار روی دکمه اتصال، استتار ترافیک ایرانی، تونل ephemeral، و پشتیبانی از روش‌های userspace/کرنل.

## ساختار

- `android/` — Kotlin (Long-press، Smart Settings، Connect interceptor، Manager سراسری)
- `native/rust/` — هسته Rust + kernel assist
- `native/c/` — C FFI
- `docs/` — مشخصات کامل
- `ui/` — Long-press، Bento، کاتالوگ آیکون‌ها
- `config/` — JSON schema

## آیکون‌ها
بخش تنظیمات → رابط کاربری → آیکون‌ها:
- سپر سه‌رنگ، طیف نئون، مخملی نارنجی، روح آبی، سایه سرخ

تصاویر با کیفیت اصلی باید در `app/src/main/assets/app_icons/` قرار گیرند.

## اتصال
با زدن دکمه اتصال، `GhostConnectInterceptor` قبل از شروع تونل اجرا می‌شود و در صورت فعال بودن GHOST، تمام ترافیک session تحت تأثیر قرار می‌گیرد.
