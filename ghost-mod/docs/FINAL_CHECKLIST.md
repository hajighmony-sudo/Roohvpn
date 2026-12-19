# چک‌لیست نهایی اتر-هوشمند

## GHOST
- [x] روشن/خاموش (ZX-style)
- [x] شدت + دستی/خودکار
- [x] Decoy CDN + اپ ایرانی
- [x] Zero-Copy + FQ-CoDel + TCP/UDP buffer
- [x] همه هسته‌ها + ConnectPipeline
- [x] موتور start/stop/liveStatus

## اتر
- [x] wg/masque/gool/mim
- [x] dialMode presets
- [x] SNI mode + underlay
- [x] AetherGhostBridge

## DPI یاب
- [x] DpiYabEngine full scan
- [x] کاشی تنظیمات
- [x] پیشنهاد شدت به GHOST

## آیکون‌ها (۸ عدد)
- [x] Catalog + Applier + Settings section
- [x] Manifest alias snippet
- [ ] کپی PNG به mipmap در ماژول app (باید در پروژه اصلی قرار گیرد — باینری از این مسیر text push نمی‌شود)

## UI تنظیمات همه تم‌ها
- [x] SettingsUiIntegration.rows()

## کار باقی‌مانده فقط در ماژول app اپ
1. صدا زدن `ConnectPipeline.run` از دکمه اتصال
2. قرار دادن ۸ تصویر در res/mipmap-*
3. اضافه کردن activity-alias از snippet به AndroidManifest
4. Render کردن SettingsUiIntegration.rows در صفحه تنظیمات
