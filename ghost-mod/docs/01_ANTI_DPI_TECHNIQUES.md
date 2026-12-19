# انواع تکنیک‌های ضد DPI (مرجع کامل از چت)

DPI ساختار بسته، SNI، فینگرپرینت TLS (JA3/JA4)، اندازه و زمان‌بندی بسته و رفتار پروتکل را بررسی می‌کند.

## ۱. سطح پایین (Packet Manipulation – Local)
- Fragmentation (تکه‌تکه کردن ClientHello و بسته‌های اولیه)
- TTL Manipulation + Fake Packets
- Header Manipulation (Host case، فاصله، ترتیب)
- Desynchronization
- Out-of-order و Random Padding

## ۲. سطح پروتکل و حمل‌ونقل
- TLS Mimicry / uTLS
- Reality (گواهی واقعی سایت‌های بزرگ)
- XTLS-Vision + Dynamic Padding
- Domain Fronting / CDN Tunneling
- Protocol Wrapping (WebSocket, gRPC, XHTTP, QUIC/Hysteria2)
- Junk Packet + Shape Randomization
- Double-hop / Multi-hop

## ۳. سطح رفتاری و آماری
- جلوگیری از الگوی ثابت اندازه و burst
- ECH در صورت پشتیبانی
- Rotation هوشمند IP و SNI
- استتار رفتاری به ترافیک روزمره

## ۴. ترکیب پیشرفته (مخصوص GHOST MOD)
- Iranian Traffic Morphing (دیجیکالا، ترب، روبیکا، نشان، شاد و ...)
- Steganography داخل ترافیک واقعی
- Covert Channel از ادغام تونل‌ها (سوراخ)
- Ephemeral self-healing tunnels
- Adaptive adversarial adjustment
- روش‌های userspace + آمادگی کرنل (Netfilter / eBPF)
