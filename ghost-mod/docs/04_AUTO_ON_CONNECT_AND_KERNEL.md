# اعمال خودکار GHOST MOD روی دکمه اتصال + روش‌های کرنل

## هنگام زدن دکمه اتصال
1. GhostConnectInterceptor.onConnectPressed اجرا می‌شود.
2. اگر GHOST روشن باشد، ConnectionPlan ساخته و به تمام موتورها تزریق می‌شود.
3. کل تونل‌ها و ترافیک آن session تحت تأثیر قرار می‌گیرند.

## روش‌های سطح‌پایین
- Userspace Aggressive: Fragmentation, Fake TTL, Desync, Padding, Junk
- در صورت Root/Desktop: Netfilter Mark و eBPF Light

جزئیات در native/rust/src/kernel/mod.rs
