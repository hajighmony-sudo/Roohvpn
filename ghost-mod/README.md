# Roohvpn · بسته اتر-هوشمند (مرتب و کامل)

```
ghost-mod/
├── README.md                 ← این فهرست
├── PROJECT_INDEX.md          ← نقشه کل قابلیت‌ها
├── docs/                     ← مشخصات 00…12
├── config/                   ← schema JSON
├── architecture/
├── ui/                       ← long-press, bento, icons, DPI tile docs
├── android/src/main/java/com/roohvpn/
│   ├── ghost/                ← GHOST MOD (ضد DPI / استتار)
│   │   ├── global/           ← Manager روشن/خاموش
│   │   ├── connect/          ← Connect + Pipeline
│   │   ├── dpi/              ← DPI یاب (جدا از GHOST)
│   │   ├── ui/               ← آیکون‌ها، تنظیمات، DPI tile
│   │   ├── zx/               ← نردبان ZX
│   │   └── integration|service
│   ├── aether/               ← اتر هوشمند + هسته سیاست
│   └── flasher/
└── native/                   ← rust/c policy
```

## سه قابلیت جدا

| قابلیت | کجا در UI | کار |
|--------|-----------|-----|
| **GHOST MOD** | تنظیمات هوشمند (long-press) + سوئیچ | ضد DPI، Decoy، صف، همه تونل‌ها |
| **DPI یاب** | تنظیمات › کاشی جدا › ورود به صفحه | اندازه‌گیری شبکه/DPI — **جدا از GHOST** |
| **اتر هوشمند** | پروفایل/هسته اتر | wg/masque/gool/mim + dialMode + scan |

DPI یاب فقط **پیشنهاد** شدت به GHOST می‌دهد؛ خودش موتور استتار نیست.
