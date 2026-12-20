# تنظیمات هوشمند — کاشی‌های بنتو

ورود: نگه‌داشتن **۲ ثانیه** روی دکمه تنظیمات.

## کاشی‌ها

| id | عنوان | کار |
|----|--------|-----|
| `ghost_mod` | GHOST MOD | ضد DPI / استتار |
| `flasher` | **فلاشر** | چراغ‌قوه اتصال/قطع (ZX) |
| `dpi_yab` | DPI یاب | فقط از تنظیمات اصلی هم در دسترس است |

## کاشی فلاشر
- مسیر: `smart_settings/flasher`
- کد: `com.roohvpn.flasher.FlasherSmartTile` + `FlasherController`
- ضربه کوتاه: روشن/خاموش
- ورود به جزئیات: زمان پالس اتصال، تعداد چشمک قطع

### اتصال به VPN Service
- شروع تونل: `flasher.onTunnelStarting()`
- ترافیک: `flasher.onTrafficObserved(down, up)`
- قطع دستی: `flasher.playManualDisconnect()`
