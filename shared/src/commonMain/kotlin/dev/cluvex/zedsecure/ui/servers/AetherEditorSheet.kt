@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.zedsecure.ui.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.domain.config.AetherShareLink
import dev.cluvex.zedsecure.ui.components.PickerField
import dev.cluvex.zedsecure.ui.platform.appVerticalScroll
import dev.cluvex.zedsecure.ui.platform.rememberAppSheetState

private val AETHER_PROTOCOLS = listOf(
    "wg" to "WireGuard",
    "masque" to "MASQUE",
    "gool" to "GOOL کلاسیک · WireGuard داخل WireGuard",
    "mim" to "MIM · MASQUE داخل MASQUE",
    "wg-over-masque" to "WireGuard داخل MASQUE",
)
private val AETHER_TRANSPORTS = listOf("h3" to "HTTP/3", "h2" to "HTTP/2")
private val AETHER_CARRIERS = listOf(
    "off" to "خاموش",
    "inside" to "داخل تونل Aether",
    "reverse" to "به‌عنوان مسیر ورودی",
    "only" to "فقط همین موتور",
)
private val AETHER_SCANS = listOf(
    "turbo" to "Turbo",
    "balanced" to "Balanced",
    "thorough" to "Thorough",
    "verified" to "Verified",
    "ironclad" to "Ironclad",
)
private val AETHER_IPS = listOf("auto" to "خودکار", "v4" to "IPv4", "v6" to "IPv6")
private val AETHER_OPENERS = listOf("auto" to "خودکار", "stun" to "STUN", "quic-v2" to "QUIC v2", "off" to "خاموش")
private val AETHER_FINGERPRINTS = listOf("chrome" to "Chrome", "chrome-120" to "Chrome 120", "firefox" to "Firefox", "semi-python" to "Semi-Python", "go" to "Go")
private val AETHER_TOR_BRIDGES = listOf("auto" to "خودکار؛ اول Tor مستقیم", "first" to "شروع مستقیم با bridge", "never" to "هرگز bridge استفاده نکن", "own" to "فقط bridgeهای دلخواه")
private val AETHER_TOR_RELAYS = listOf("auto" to "خودکار", "only" to "فقط relayهای عمومی", "off" to "فقط BridgeDB")
private val AETHER_PSIPHON_MODES = listOf("auto" to "خودکار", "cdn" to "CDN / Fronting", "direct" to "اتصال مستقیم")
private val AETHER_PSIPHON_TACTICS = listOf("auto" to "خودکار", "on" to "فعال", "off" to "غیرفعال")

@Composable
fun AetherEditorSheet(
    initialLink: String? = null,
    initialName: String = "",
    onDismiss: () -> Unit,
    onSave: (name: String, link: String) -> Unit,
) {
    val initial = initialLink.orEmpty()
    val info = remember(initial) { AetherShareLink.inspect(initial) }
    fun parameter(key: String, fallback: String = ""): String =
        AetherShareLink.parameter(initial, key) ?: fallback

    var name by remember(initial, initialName) {
        mutableStateOf(initialName.ifBlank { info?.name ?: "Aether" })
    }
    var protocol by remember(initial) { mutableStateOf(info?.protocol ?: "wg") }
    var transport by remember(initial) { mutableStateOf(parameter("transport", "h3")) }
    var tor by remember(initial) { mutableStateOf(parameter("tor", "off").let { if (it == "chain") "inside" else it }) }
    var psiphon by remember(initial) { mutableStateOf(parameter("psiphon", "off").let { if (it == "chain") "inside" else it }) }
    var scan by remember(initial) { mutableStateOf(parameter("scan", "balanced")) }
    var ip by remember(initial) { mutableStateOf(parameter("ip", "v4").let { if (it == "both") "auto" else it }) }
    var endpoint by remember(initial) { mutableStateOf(info?.endpoint.orEmpty()) }
    var innerEndpoint by remember(initial) { mutableStateOf(parameter("inner-endpoint", parameter("inner"))) }
    var listenPort by remember(initial) { mutableStateOf(parameter("port", "10819")) }
    var exitCountry by remember(initial) { mutableStateOf(parameter("exit", parameter("exit-country"))) }
    var handshakeVia by remember(initial) { mutableStateOf(parameter("handshake-via", parameter("handshake"))) }
    var obfuscation by remember(initial) { mutableStateOf(parameter("obfs", parameter("obfuscation"))) }
    var masqueSni by remember(initial) { mutableStateOf(parameter("masque-sni", parameter("sni"))) }
    var fragment by remember(initial) { mutableStateOf(parameter("fragment") in setOf("1", "true")) }
    var ech by remember(initial) { mutableStateOf(parameter("ech") in setOf("1", "true")) }
    var opener by remember(initial) { mutableStateOf(parameter("opener", "auto")) }
    var tlsFingerprint by remember(initial) { mutableStateOf(parameter("fingerprint", "chrome")) }
    var nat64 by remember(initial) { mutableStateOf(parameter("nat64")) }
    var dns by remember(initial) { mutableStateOf(parameter("dns")) }
    var routeBlock by remember(initial) { mutableStateOf(parameter("route-block", parameter("block"))) }
    var routeDirect by remember(initial) { mutableStateOf(parameter("route-direct", parameter("direct"))) }
    var fragmentSize by remember(initial) { mutableStateOf(parameter("fragment-size")) }
    var fragmentDelay by remember(initial) { mutableStateOf(parameter("fragment-delay")) }
    var echDns by remember(initial) { mutableStateOf(parameter("ech-dns")) }
    var echDomain by remember(initial) { mutableStateOf(parameter("ech-domain")) }
    var torBridges by remember(initial) { mutableStateOf(parameter("tor-bridges", "auto")) }
    var torBridgeLines by remember(initial) { mutableStateOf(parameter("tor-bridge-lines")) }
    var torRelays by remember(initial) { mutableStateOf(parameter("tor-relays", "auto")) }
    var psiphonMode by remember(initial) { mutableStateOf(parameter("psiphon-mode", "auto")) }
    var psiphonTactics by remember(initial) { mutableStateOf(parameter("psiphon-tactics", "auto")) }
    var psiphonCdnIps by remember(initial) { mutableStateOf(parameter("psiphon-cdn-ips")) }
    var psiphonCdnSni by remember(initial) { mutableStateOf(parameter("psiphon-cdn-sni")) }
    var psiphonCdnSets by remember(initial) { mutableStateOf(parameter("psiphon-cdn-sets")) }
    var psiphonRegion by remember(initial) { mutableStateOf(parameter("psiphon-region")) }

    val validPort = listenPort.toIntOrNull()?.let { it in 1024..65532 } == true
    val endpointPattern = remember {
        Regex("""^(?:\[[0-9A-Fa-f:.%]+\]|[A-Za-z0-9.-]+):([0-9]{1,5})$""")
    }
    fun validEndpointValue(value: String): Boolean {
        if (value.isBlank()) return true
        val match = endpointPattern.matchEntire(value.trim()) ?: return false
        return match.groupValues[1].toIntOrNull()?.let { it in 1..65535 } == true
    }
    val validEndpoint = validEndpointValue(endpoint)
    val validInnerEndpoint = validEndpointValue(innerEndpoint)
    val validFragmentSize = fragmentSize.isBlank() || Regex("""[0-9]+(?:-[0-9]+)?""").matches(fragmentSize)
    val validFragmentDelay = fragmentDelay.isBlank() || Regex("""[0-9]+(?:-[0-9]+)?""").matches(fragmentDelay)
    val validTorBridges = tor != "off" && torBridges == "own" && torBridgeLines.isBlank()
    val needsInner = protocol == "gool" || protocol == "mim" || protocol == "wg-over-masque"
    val usesMasque = protocol in setOf("masque", "mim", "wg-over-masque")
    val reverseCarrierUnsupported = (tor == "reverse" || psiphon == "reverse") &&
        protocol in setOf("wg", "gool")
    val onlyCarrierConflict = (tor == "only" && psiphon != "off") ||
        (psiphon == "only" && tor != "off")
    val validCarrierCombination = !reverseCarrierUnsupported && !onlyCarrierConflict

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberAppSheetState(),
    ) {
        Column(
            Modifier.fillMaxWidth().appVerticalScroll(rememberScrollState()).imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("ویرایشگر پروفایل Aether", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "این پروفایل از هسته مستقل Aether استفاده می‌کند. Psiphon و Tor انتخاب‌شده در این بخش، نسخه داخلی Aether هستند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("نام پروفایل") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            PickerField("پروتکل WARP", AETHER_PROTOCOLS, protocol, { protocol = it })
            if (usesMasque) PickerField("انتقال MASQUE", AETHER_TRANSPORTS, transport, { transport = it })
            OutlinedTextField(
                value = endpoint,
                onValueChange = { endpoint = it },
                label = { Text(if (protocol == "gool" || protocol == "mim") "مسیر بیرونی host:port" else "سرور host:port") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (needsInner) {
                OutlinedTextField(
                    value = innerEndpoint,
                    onValueChange = { innerEndpoint = it },
                    label = { Text("مسیر داخلی host:port") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            PickerField("حالت اسکن", AETHER_SCANS, scan, { scan = it })
            PickerField("نسخه IP", AETHER_IPS, ip, { ip = it })
            OutlinedTextField(
                value = listenPort,
                onValueChange = { listenPort = it.filter(Char::isDigit).take(5) },
                label = { Text("پورت SOCKS محلی") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("عدد بین 1024 و 65532") },
                isError = !validPort,
            )
            OutlinedTextField(
                value = exitCountry,
                onValueChange = { exitCountry = it.uppercase().take(2) },
                label = { Text("کشور خروجی (کد دوحرفی، اختیاری)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = dns,
                onValueChange = { dns = it },
                label = { Text("DNS resolverها (با کاما جدا شوند، اختیاری)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("مسیریابی ترافیک Aether", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "قواعد زیر داخل خود هسته Aether اعمال می‌شوند؛ ابتدا Block، سپس Direct و در غیر این صورت ترافیک از تونل عبور می‌کند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = routeDirect,
                onValueChange = { routeDirect = it },
                label = { Text("عبور مستقیم خارج از تونل (هر قانون در یک خط)") },
                supportingText = { Text("مثال: private ، example.org ، 10.0.0.0/8 ، port:25") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = routeBlock,
                onValueChange = { routeBlock = it },
                label = { Text("مسدودسازی مقصدها (هر قانون در یک خط)") },
                supportingText = { Text("مثال: ads.example ، keyword:tracker ، 192.0.2.0/24") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            if (usesMasque) {
                PickerField("TLS fingerprint", AETHER_FINGERPRINTS, tlsFingerprint, { tlsFingerprint = it })
                if (transport == "h3" && tor != "reverse" && psiphon != "reverse") {
                    PickerField("HTTP/3 opener", AETHER_OPENERS, opener, { opener = it })
                }
                OutlinedTextField(
                    value = masqueSni,
                    onValueChange = { masqueSni = it },
                    label = { Text("MASQUE SNI (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = handshakeVia,
                    onValueChange = { handshakeVia = it },
                    label = { Text("Handshake via (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = obfuscation,
                    onValueChange = { obfuscation = it },
                    label = { Text("الگوی Obfuscation (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (protocol == "wg-over-masque") {
                    OutlinedTextField(
                        value = nat64,
                        onValueChange = { nat64 = it },
                        label = { Text("NAT64 (اختیاری؛ auto یا کشور/Prefix)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (transport == "h2") {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Fragmentation", modifier = Modifier.weight(1f))
                        Switch(checked = fragment, onCheckedChange = { fragment = it })
                    }
                }
                if (fragment && transport == "h2") {
                    OutlinedTextField(
                        value = fragmentSize,
                        onValueChange = { fragmentSize = it.filter { ch -> ch.isDigit() || ch == '-' }.take(12) },
                        label = { Text("Fragment size (مثلاً 8-16)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = fragmentDelay,
                        onValueChange = { fragmentDelay = it.filter { ch -> ch.isDigit() || ch == '-' }.take(12) },
                        label = { Text("Fragment delay به ms (مثلاً 2-10)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Encrypted Client Hello (ECH)", modifier = Modifier.weight(1f))
                    Switch(checked = ech, onCheckedChange = { ech = it })
                }
                if (ech) {
                    OutlinedTextField(
                        value = echDns,
                        onValueChange = { echDns = it },
                        label = { Text("ECH DNS resolver (اختیاری)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = echDomain,
                        onValueChange = { echDomain = it },
                        label = { Text("ECH domain (اختیاری)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Text("موتورهای داخلی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            PickerField("Tor داخلی Aether", AETHER_CARRIERS, tor, { tor = it })
            if (tor != "off") {
                PickerField("Bridgeهای Tor", AETHER_TOR_BRIDGES, torBridges, { torBridges = it })
                if (torBridges == "own") {
                    OutlinedTextField(
                        value = torBridgeLines,
                        onValueChange = { torBridgeLines = it },
                        label = { Text("خطوط Bridge شخصی؛ هر Bridge در یک خط") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (torBridges == "auto" || torBridges == "first") {
                    PickerField("منبع relayهای Tor", AETHER_TOR_RELAYS, torRelays, { torRelays = it })
                }
            }
            PickerField("Psiphon داخلی Aether", AETHER_CARRIERS, psiphon, { psiphon = it })
            if (psiphon != "off" || handshakeVia.isNotBlank()) {
                PickerField("روش Psiphon", AETHER_PSIPHON_MODES, psiphonMode, { psiphonMode = it })
                PickerField("Psiphon tactics", AETHER_PSIPHON_TACTICS, psiphonTactics, { psiphonTactics = it })
                OutlinedTextField(
                    value = psiphonRegion,
                    onValueChange = { psiphonRegion = it.uppercase().take(2) },
                    label = { Text("منطقه خروج Psiphon (کد دوحرفی)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (psiphonMode != "direct") {
                    OutlinedTextField(
                        value = psiphonCdnIps,
                        onValueChange = { psiphonCdnIps = it },
                        label = { Text("IPهای CDN دلخواه (اختیاری)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (psiphonCdnIps.isNotBlank()) {
                        OutlinedTextField(
                            value = psiphonCdnSni,
                            onValueChange = { psiphonCdnSni = it },
                            label = { Text("CDN SNI دلخواه") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = psiphonCdnSets,
                        onValueChange = { psiphonCdnSets = it },
                        label = { Text("CDN setها (مثلاً cloudflare,fastly)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Text(
                "این انتخاب‌ها با موتورهای مستقل Tor و Psiphon برنامه جدا هستند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!validCarrierCombination) {
                Text(
                    if (reverseCarrierUnsupported) {
                        "حالت Reverse برای WireGuard ساده و GOOL کلاسیک پشتیبانی نمی‌شود؛ از MASQUE، MIM یا WireGuard داخل MASQUE استفاده کن."
                    } else {
                        "حالت Tor-only و Psiphon-only را نمی‌توان هم‌زمان فعال کرد."
                    },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (!validEndpoint || !validInnerEndpoint) {
                Text(
                    "آدرس باید به شکل host:port یا [IPv6]:port باشد و پورت بین 1 تا 65535 قرار بگیرد.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Button(
                enabled = name.isNotBlank() && validPort && validEndpoint && validInnerEndpoint &&
                    validFragmentSize && validFragmentDelay && !validTorBridges && validCarrierCombination,
                onClick = {
                    val link = AetherShareLink.build(
                        name = name.trim(),
                        protocol = protocol,
                        transport = transport,
                        tor = tor,
                        psiphon = psiphon,
                        scan = scan,
                        ip = ip,
                        endpoint = endpoint,
                        innerEndpoint = innerEndpoint,
                        listenPort = listenPort,
                        exitCountry = exitCountry,
                        handshakeVia = handshakeVia,
                        obfuscation = obfuscation,
                        masqueSni = masqueSni,
                        fragment = fragment,
                        ech = ech,
                        opener = opener,
                        tlsFingerprint = tlsFingerprint,
                        nat64 = nat64,
                        dns = dns,
                        fragmentSize = fragmentSize,
                        fragmentDelay = fragmentDelay,
                        echDns = echDns,
                        echDomain = echDomain,
                        torBridges = torBridges,
                        torBridgeLines = torBridgeLines,
                        torRelays = torRelays,
                        psiphonMode = psiphonMode,
                        psiphonTactics = psiphonTactics,
                        psiphonCdnIps = psiphonCdnIps,
                        psiphonCdnSni = psiphonCdnSni,
                        psiphonCdnSets = psiphonCdnSets,
                        psiphonRegion = psiphonRegion,
                        routeBlock = routeBlock,
                        routeDirect = routeDirect,
                    )
                    onSave(name.trim(), link)
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                Text("ذخیره پروفایل", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
