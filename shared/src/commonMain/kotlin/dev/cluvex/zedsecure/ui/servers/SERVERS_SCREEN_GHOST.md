# ServersScreen + GHOST MOD (اتر-هوشمند)

## فایل‌ها
- `ServersScreen.kt` — صفحه اصلی سرورها (موجود)
- `ServersScreenGhostExtras.kt` — بنر GHOST، فیلتر ضد DPI، badge، EmptyState تقویت‌شده

## اتصال به ServersScreen

1. پارامترهای اختیاری:
```kotlin
ghostModEnabled: Boolean = false,
ghostIntensityLevel: String = "off",
onOpenGhostSettings: (() -> Unit)? = null,
```

2. زیر هدر:
```kotlin
if (ghostModEnabled) {
    GhostServersBanner(
        intensityLevel = ghostIntensityLevel,
        onOpenSettings = onOpenGhostSettings,
    )
}
```

3. روی کارت سرور اگر `ServersGhostSupport.isAntiDpiFriendly(profile)`:
```kotlin
GhostReadyBadge()
```

4. فیلتر لیست:
```kotlin
order.filter { p ->
    ServersGhostSupport.matchesQuery(p, needle) &&
    (!ghostFilterOnly || ServersGhostSupport.isAntiDpiFriendly(p))
}
```

5. قبل از Connect سراسری: `GhostConnectInterceptor.onConnectPressed`

## تقویت‌های UX
- بنر وضعیت شدت GHOST
- چیپ فیلتر Reality / ضد DPI
- Empty state با ۳ اقدام سریع
- تشخیص پروفایل‌های سازگار با anti-DPI از روی نام/نوع
