# GHOST روی همه هسته‌ها + عبور از تونل اتر

## اصل
GHOST MOD یک **لایه سیاست سراسری** است، نه یک هسته جدا.
با Connect، همان ConnectionPlan به **تمام موتورهای فعال** تزریق می‌شود:

| موتور | نحوه اثر GHOST |
|--------|----------------|
| **Xray** | streamSettings / reality / uTLS / fragmentation hints |
| **sing-box** | outbound TLS/uTLS / multiplex / padding hints |
| **Aether** | dial/decoy، underlay، scan، path از داخل تونل |
| **WireGuard / AmneziaWG** | فقط لایه‌های queue/zero-copy و decoy سطح تونل |
| **OpenConnect / IKEv2 / SSH / DNS tunnel** | queue + buffering + در صورت پشتیبانی wrap |
| **Chain / Multi-hop** | GHOST روی hop اول (خروجی کاربر) و در صورت doubleHop روی مسیر |

اگر موتوری پارامتری را نفهمد، **نادیده + fallback** — اتصال نباید بشکند.

---

## عبور از تونل اتر (Aether tunnel path)

وقتی پروفایل/موتور Aether است و GHOST روشن است:

1. `GhostConnectInterceptor` → `ConnectionPlan`
2. `GhostEngineInterceptor.interceptOutbound("aether")` → extras
3. AetherController / underlay این extras را می‌خواند:
   - decoy CDN / server_name
   - iranian decoy policy (رفتاری)
   - intensity → سطح اسکن/مسیر
   - zero_copy / queue hints برای رله تونل
4. ترافیک کاربر از **داخل تونل Aether** عبور می‌کند؛ GHOST شکل و صف را تنظیم می‌کند نه اینکه تونل را دور بزند.

```
[اپ‌ها] → VpnService TUN → [GHOST policy] → [Aether / Xray / … tunnel] → اینترنت
```

---

## موتور GHOST (کار واقعی)

`GhostModEngine` دیگر فقط config نگه نمی‌دارد:

- `start()` / `stop()` lifecycle
- `runAutomaticAnalysis()` از شبکه/اپراتور
- `buildPlanForEngine(engineId)` برای هر هسته
- `applyToAllEngines()` لیست موتورهای session
- وضعیت زنده: enabled, intensity, activeEngines[], decoySummary, zcLevel, queueMode

Native `ghost_core` در صورت load شدن برای flagهای سطح‌پایین؛ وگرنه Kotlin-only policy.
