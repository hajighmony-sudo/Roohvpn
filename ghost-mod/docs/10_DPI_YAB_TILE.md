# کاشی «DPI یاب» در تنظیمات (همه تم‌ها)

## محل قرارگیری
در **صفحه تنظیمات** (و در صورت وجود تنظیمات هوشمند / Bento) یک کاشی یا ردیف ثابت:

**نام:** DPI یاب  
**کلید id:** `dpi_yab`  
**ظاهر:** در تمام تم‌ها (Classic / Bento / Glass / Noir / Pixel / …)

## رفتار فعلی (فاز ۱ — فقط UI)
- نمایش کاشی
- با ضربه: صفحه یا شیت «به‌زودی» / placeholder
- هنوز منطق تشخیص DPI پیاده نشده (طبق درخواست: بعداً مشخص می‌شود)

## اتصال بعدی (فاز ۲ — بعد از دستور کاربر)
منطق DPI یاب می‌تواند به GHOST وصل شود (مثلاً تغذیه `runAutomaticAnalysis` یا شدت پیشنهادی) — **فقط پس از تعریف شما**.

## پیاده‌سازی پیشنهادی
- Compose: `DpiYabSettingsTile` در لیست تنظیمات مشترک
- یا در Bento Smart Settings کنار GHOST
- string resources: `settings_dpi_yab` / `settings_dpi_yab_subtitle`
