# اثر سراسری GHOST MOD روی کل برنامه

## نقاط اثر
1. **GhostModManager** — state سراسری (StateFlow + broadcast)
2. **GhostConnectInterceptor** — قبل از Connect
3. **GhostEngineInterceptor** — hints به Xray/sing-box/Aether
4. **GhostAwareVpnHooks** — به‌روزرسانی زنده VpnService / صف / zero-copy
5. **ServersScreen extras** — بنر و فیلتر UI
6. **Smart Settings** — Long-press تنظیمات

## قوانین
- اگر GHOST خاموش باشد هیچ overhead اضافه نشود
- اگر روشن باشد تمام تونل‌های همان session تحت ConnectionPlan باشند
- تغییر شدت در حین اتصال → publish و hooks
- fallback اجباری برای zero-copy و queue روی اندروید غیروت
