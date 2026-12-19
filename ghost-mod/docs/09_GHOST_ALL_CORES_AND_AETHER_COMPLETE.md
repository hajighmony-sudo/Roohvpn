# GHOST برای تمام هسته‌ها + تکمیل قابلیت‌های اتر

**قانون طلایی:** GHOST یک **سیاست نشست سراسری** است. با روشن بودن، روی هر هسته‌ای که Connect می‌شود اعمال می‌شود — نه فقط Xray.

هر هسته فقط قابلیت‌هایی را که واقعاً می‌تواند اجرا کند می‌گیرد؛ بقیه به‌صورت `supported=false` در گزارش می‌مانند و اتصال را خراب نمی‌کنند.

---

## ۱. هسته‌های تحت پوشش GHOST

| هسته | مسیر GHOST | نوع آداپتور |
|------|------------|------------|
| **Xray** | Fragment outbound + uTLS/Reality fingerprint از hints | Full-ish (TLS path) |
| **SNI Spoof** | همان builder Xray در صورت سازگاری پروفایل | Full-ish |
| **sing-box** | `SingBoxTuning` روی outboundهای TLS سازگار | Full-ish (TLS؛ نه QUIC خام) |
| **Aether** | MASQUE/H2 fingerprint + Smart profile hints + underlay | Full-ish (مسیر TLS/MASQUE) |
| **Aether Smart** | قبل از ساخت پروفایل: intensity/decoy/queue وارد Advisor | Policy + Aether |
| **Cross-chain** | GHOST روی **هر عضو** جدا با آداپتور همان عضو | Delegated |
| **OpenConnect** | فقط lifecycle نشست + queue/buffer hints سطح VpnService | Lifecycle + perf hints |
| **Psiphon** | lifecycle + اختیاری country/params از auto analysis | Lifecycle |
| **Tor** | lifecycle نشست | Lifecycle |
| **SSH** | lifecycle نشست | Lifecycle |
| **DNS Tunnel / MasterDNS** | lifecycle + عدم تزریق TLS بی‌معنی | Lifecycle |
| **WireGuard / AmneziaWG** | lifecycle + zero-copy/queue hints روی سوکت UDP | Lifecycle + UDP perf |
| **IKEv2 سیستمی** | خارج از کنترل کامل اپ — فقط وضعیت NOT_SUPPORTED | Unsupported |
| **Hysteria2 / TUIC / Naive** | از طریق Xray یا sing-box builder والد | Via parent engine |

**نتیجه:** هیچ هسته‌ای «فراموش‌شده» نیست؛ یا CONFIGURED / CONDITIONAL / LIFECYCLE_ONLY / DELEGATED / NOT_SUPPORTED.

---

## ۲. نقشه قابلیت GHOST → هسته

| قابلیت GHOST | Xray | sing-box | Aether | WG/UDP | OC/Psiphon/Tor/SSH/DNS |
|--------------|------|----------|--------|--------|------------------------|
| Fragmentation | ✓ | ✓ TLS | MASQUE H2 | — | — |
| uTLS / fingerprint | ✓ | ✓ TLS | ✓ presetهای شناخته‌شده | — | — |
| Reality / Vision | ✓ | محدود | — | — | — |
| Intensity در session | ✓ | ✓ | ✓ | ✓ | ✓ |
| Iranian/CDN Decoy policy | hint | hint | hint+Smart | hint | hint |
| Zero-copy / queue hints | Vpn path | Vpn path | Vpn path | UDP path | Vpn path |
| Lifecycle Connect/Disconnect | ✓ | ✓ | ✓ | ✓ | ✓ |

Deeper packet tricks (fake TTL, desync, wormhole split) فقط وقتی مسیر native واقعی موجود باشد؛ تا آن زمان در UI به‌عنوان «برنامه‌ریزی‌شده / غیر فعال در این هسته» می‌مانند — طبق `GHOST_ALL_CORES_STATUS.md`.

---

## ۳. تکمیل قابلیت‌های اتر (Aether) در کنار GHOST

### ۳.۱ قابلیت‌های هسته اتر (مرجع محصول)
- WireGuard
- MASQUE (HTTP/3 و HTTP/2)
- GOOL / MIM / WireGuard-over-MASQUE
- Psiphon و Tor اختیاری به‌صورت underlay/mode
- Endpoint scanning
- پروفایل `aether://`
- **Aether Smart:** انتخاب شروع بر اساس NetworkCapabilities (wifi/cellular/ethernet، metered، bandwidth)

### ۳.۲ ماژول‌های کد موجود در اپ
`AetherController`, `AetherCoreManager`, `AetherDelayTester`, `AetherEndpoint`, `AetherEnums`, `AetherIdentityManager`, `AetherLinkParser`, `AetherProfile`, `AetherRouteSelector`, `AetherScanner`, `AetherSmartAdvisor`, `AetherSmartSniPool`, `AetherSocksUdpRelay`, `AetherTlsFingerprint`, `AetherUnderlayManager`

### ۳.۳ پل GHOST → اتر (کامل)

| ورودی GHOST | اثر روی اتر |
|-------------|-------------|
| enabled + intensity | ثبت در session meta؛ Advisor در Smart سخت‌گیرانه‌تر/آزادتر |
| uTLS fingerprint | فقط presetهای CLI اتر: chrome, chrome-120, firefox, semi-python, go |
| fragmentation | ترجیح مسیر MASQUE روی HTTP/2 وقتی intensity متوسط/زیاد |
| zero_copy / udp_batch | hint به مسیر UDP/MASQUE و relay |
| fq_codel / backlog | سقف صف userspace در مسیر تونل اتر |
| iranian_decoy / cdn_decoy | فقط policy/meta برای UI و انتخاب SNI pool هوشمند — بدون ادعای packet morph |
| double_hop | ترجیح underlay Psiphon/Tor در Smart اگر intensity بالا و شبکه محدود |

### ۳.۴ Aether Smart + GHOST (ترتیب)
1. کاربر Connect یا Smart Setup
2. `GhostConnectInterceptor` / StartPlanner → همگام‌سازی GHOST
3. `AetherSmartAdvisor` شبکه فیزیکی را می‌خواند (نه IMSI/شماره)
4. GHOST intensity/decoy/queue وارد پیشنهاد پروفایل می‌شود
5. Scanner / RouteSelector / Underlay در صورت نیاز
6. `TunnelReadiness` پروب SOCKS
7. در قطع: interceptor disconnect + پاکسازی session meta

### ۳.۵ مرزهای صادقانه اتر (باید در UI هم باشد)
- Smart تضمین اتصال همه شبکه‌ها نیست
- پروب SOCKS ≠ اثبات ترافیک همه اپ‌ها از TUN
- CPU/باتری گزارش‌شده لزوماً سهم فقط باینری اتر نیست
- بدون روت: zero-copy/qdisc کرنل محدود

---

## ۴. جریان یکپارچه همه هسته‌ها

```
Connect pressed
  → GhostModManager (policy)
  → GhostConnectInterceptor.ConnectionPlan
  → GhostMultiCoreBridge.apply(engineType, profile, plan)
       ├─ XrayGhostAdapter
       ├─ SingBoxGhostAdapter
       ├─ AetherGhostAdapter (+ Smart hooks)
       ├─ CrossChainGhostAdapter (per member)
       └─ LifecycleOnlyAdapter (OC, Psiphon, Tor, SSH, DNS, WG…)
  → engine start
  → GhostAwareVpnHooks.onTunnelStarting (queue/zc hints)
```

---

## ۵. وضعیت انتشار

- سیاست و آداپتور برای **همه هسته‌ها** تعریف شده است.
- اجراشدن واقعی هر تیک = فقط اگر در JSON/link/config همان هسته دیده شود (`CONFIGURED`).
- تکمیل اتر از نظر قابلیت محصول + پل GHOST در این سند و فایل‌های bridge آمده است.
- آزمون دستگاه واقعی همچنان در `DEVICE_ACCEPTANCE_PLAN.md` و چک‌لیست نهایی.
