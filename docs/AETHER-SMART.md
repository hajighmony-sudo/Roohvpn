# اتر هوشمند (Aether Smart)

Aether Smart یک پروفایل **بدون کانفیگ دستی** است که کنار اتر معمولی قرار می‌گیرد.

## وضعیت این شاخه

| جزء | وضعیت |
|-----|--------|
| `AetherSmartAdvisor.kt` | کامل — نردبان تصمیم، ضد DPI، fallback، hysteresis |
| `AetherSmartSniPool.kt` | کامل — SNI ایرانی گروه‌بندی‌شده + Cloudflare |
| `AetherSmartSetupSheet.kt` | کامل — شیت یک‌ضرب فارسی |
| `ConfigRepository.addAetherSmart` | موجود |
| `StartPlanner` مسیر Smart | موجود |
| `ServersScreen` دکمه ورود | **باید از main بازگردانده و پچ Smart اعمال شود** |

اگر `ServersScreen.kt` فقط حاوی `TOO_LARGE_USE_ALTERNATE` است، از `main` بازیابی کنید و پچ زیر را اعمال کنید (یا فایل کامل را از artifact محلی جایگزین کنید).

## مالکیت زمان اجرا

- هر تلاش اتصال یک `AetherProfile` تازه می‌سازد و از طریق `AetherController` / `AetherCoreManager` شروع می‌شود.
- Pure / Psiphon داخلی / Tor داخلی / Psiphon+Tor — نه کنترلرهای جداگانه اپ.

## ورودی‌های خودکار (حریم خصوصی)

فقط `NetworkCapabilities` فیزیکی: transport، metered/roaming، validated/captive، bandwidth تخمینی.

**هرگز:** شماره، IMSI، ICCID، مخاطبین، لوکیشن، حساب اپراتور.

## نردبان تصمیم

| underlay | انتخاب اولیه |
|----------|----------------|
| بدون اینترنت / captive | preflight؛ تونل شروع نمی‌شود |
| موبایل متره خیلی ضعیف (هر دو BW پایین) | MASQUE/H2 + **Psiphon+Tor** + IRONCLAD + fragment aggressive |
| موبایل متره محدود / unvalidated | MASQUE/H2 + **Psiphon** + FULL/IRONCLAD |
| موبایل متره با BW قابل قبول | MASQUE/H2 **Pure** + fragment + **SNI ایرانی** |
| لینک متره غیرسلولی ضعیف | MASQUE/H2 + **Tor** |
| Wi‑Fi / Ethernet سالم | **WireGuard/HTTP3** Pure |

`endpoint` همیشه `null`؛ اسکنر native peer پیدا می‌کند.

## API

```kotlin
val assessment = AetherSmartAdvisor.assess(context)
AetherSmartAdvisor.startBlockReason(assessment)?.let { /* UI message */ }
val profile = AetherSmartAdvisor.createProfile(context, assessment)
// repository.addAetherSmart() از UI
val next = AetherSmartAdvisor.fallbackProfiles(context, failed, capabilities)
```

## UI

`AetherSmartSetupSheet` — مراحل: بررسی شبکه → مسیر ضدسانسور → ضد DPI → ساخت پروفایل → افزودن به لیست.

### پچ حداقلی `ServersScreen` (بعد از بازیابی از main)

1. state: `var showAetherSmart by remember { mutableStateOf(false) }`
2. در `AddServerSheet` / `GlassAddServerSheet`: پارامتر `onAetherSmart` و ردیف `Res.string.aether_smart_add_title`
3. بلوک:
```kotlin
if (showAetherSmart) {
    AetherSmartSetupSheet(
        onDismiss = { showAetherSmart = false },
        onComplete = {
            repository.addAetherSmart()
            onServerActivated()
        },
    )
}
```

## تست

```bash
./gradlew :app:testDebugUnitTest --tests "dev.cluvex.zedsecure.core.aether.AetherSmartAdvisorTest"
```
