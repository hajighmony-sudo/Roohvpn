# Wormhole و ارتباط با Aether

## Wormhole در GHOST
- تونل‌های ephemeral کوتاه‌عمر
- ادغام/شکافت مسیر برای کانال کنترل مخفی/نیمه‌مخفی (covert)
- خودترمیمی در صورت قطع مسیر

## Aether
هسته Aether در Roohvpn/PattNG مسئول حمل واقعی (WARP/MASQUE/… و مسیرهای کمکی) است.
GHOST به Aether **پارامتر سیاست** می‌دهد (decoy, intensity, zero-copy, queue)؛ منطق بسته داخل Aether/Xray می‌ماند.

## ترتیب
1. کاربر Connect می‌زند
2. GHOST ConnectionPlan ساخته می‌شود
3. Aether/Xray/sing-box با extras راه‌اندازی می‌شوند
4. در حین اتصال، تغییر شدت از Manager به hooks می‌رسد
