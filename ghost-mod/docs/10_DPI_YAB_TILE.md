# DPI یاب — مشخصات اجرایی

## UI
کاشی تنظیمات در **همه تم‌ها**: عنوان «DPI یاب»

## موتور
`com.roohvpn.ghost.dpi.DpiYabEngine.runFullScan()`

### اندازه می‌گیرد
**تأخیر:** RTT/TCP/TLS/DNS/TTFB، min/avg/max، jitter، timeout rate  
**IP/اپراتور:** نوع شبکه، roaming، MCC/MNC، bandwidth گزارش‌شده، DNS، MTU، v4/v6  
**رادیو:** RSRP/RSRQ/RSSI/RSSNR و فیلدهای NR در صورت permission  
**ترافیک:** RX/TX موبایل و کل (TrafficStats)  
**ناهنجاری:** timeout، jitter، throttle_suspect (رادیو خوب + پهنای‌باند کم)

### خروجی
`dpiScore` 0–100 · `dpiLevel` · `suggestedGhostIntensity` → قابل اعمال روی GHOST

### بدون روت
مواردی مثل TCP CWND کامل / routing table خام کرنل در گزارش limited علامت می‌خورند.

### اتصال به GHOST
`GhostModManager.runDpiYab(context, applySuggestionToGhost = true)`
