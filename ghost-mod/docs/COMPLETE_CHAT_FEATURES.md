# GHOST MOD تکمیل‌شده v2.3 · اتر-هوشمند

## موتور کار می‌کند
- GhostModEngine.start/stop/liveStatus
- applyToAllEngines(xray, sing-box, aether, …)
- buildPlanForEngine + Aether tunnel pass-through flags
- auto analysis از شبکه/اپراتور

## همه هسته‌ها
GHOST روی Xray / sing-box / Aether / WG / سایر با fallback

## اتر
ترافیک از داخل تونل Aether عبور می‌کند؛ GHOST سیاست decoy/queue/intensity می‌دهد

## Decoy + Zero-Copy + FQ-CoDel
طبق docs 07 و 08

## تنظیمات — همه تم‌ها
کاشی **DPI یاب** (`DpiYabSettingsTile`) — فاز ۱ فقط UI/placeholder

## Connect
GhostConnectInterceptor → perEngineExtras + aetherTunnelPassThrough
