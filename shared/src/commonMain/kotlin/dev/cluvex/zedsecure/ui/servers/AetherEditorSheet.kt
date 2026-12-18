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
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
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

@Composable
fun AetherEditorSheet(
    initialLink: String? = null,
    initialName: String = "",
    onDismiss: () -> Unit,
    onSave: (name: String, link: String) -> Unit,
) {
    val initial = initialLink.orEmpty()
    val info = remember(initial) { AetherShareLink.inspect(initial) }
    fun parameter(key: String, fallback: String = "") = remember(initial, key, fallback) {
        AetherShareLink.parameter(initial, key) ?: fallback
    }

    var name by remember(initial, initialName) {
        mutableStateOf(initialName.ifBlank { info?.name ?: "Aether" })
    }
    var protocol by remember(initial) { mutableStateOf(info?.protocol ?: "wg") }
    var transport by remember(initial) { mutableStateOf(parameter("transport", "h3")) }
    var tor by remember(initial) { mutableStateOf(parameter("tor", "off").let { if (it == "chain") "inside" else it }) }
    var psiphon by remember(initial) { mutableStateOf(parameter("psiphon", "off").let { if (it == "chain") "inside" else it }) }
    var scan by remember(initial) { mutableStateOf(parameter("scan", "turbo")) }
    var ip by remember(initial) { mutableStateOf(parameter("ip", "auto").let { if (it == "both") "auto" else it }) }
    var endpoint by remember(initial) { mutableStateOf(info?.endpoint.orEmpty()) }
    var innerEndpoint by remember(initial) { mutableStateOf(parameter("inner-endpoint", parameter("inner"))) }
    var listenPort by remember(initial) { mutableStateOf(parameter("port", "10819")) }
    var exitCountry by remember(initial) { mutableStateOf(parameter("exit", parameter("exit-country"))) }
    var handshakeVia by remember(initial) { mutableStateOf(parameter("handshake-via", parameter("handshake"))) }
    var obfuscation by remember(initial) { mutableStateOf(parameter("obfs", parameter("obfuscation"))) }
    var masqueSni by remember(initial) { mutableStateOf(parameter("masque-sni", parameter("sni"))) }
    var fragment by remember(initial) { mutableStateOf(parameter("fragment") in setOf("1", "true")) }
    var ech by remember(initial) { mutableStateOf(parameter("ech") in setOf("1", "true")) }

    val validPort = listenPort.toIntOrNull()?.let { it in 1024..65532 } == true
    val needsInner = protocol == "gool" || protocol == "mim" || protocol == "wg-over-masque"
    val usesMasque = protocol in setOf("masque", "mim", "wg-over-masque")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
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
            if (usesMasque) {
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Fragmentation", modifier = Modifier.weight(1f))
                    Switch(checked = fragment, onCheckedChange = { fragment = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Encrypted Client Hello (ECH)", modifier = Modifier.weight(1f))
                    Switch(checked = ech, onCheckedChange = { ech = it })
                }
            }
            Text("موتورهای داخلی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            PickerField("Tor داخلی Aether", AETHER_CARRIERS, tor, { tor = it })
            PickerField("Psiphon داخلی Aether", AETHER_CARRIERS, psiphon, { psiphon = it })
            Text(
                "این انتخاب‌ها با موتورهای مستقل Tor و Psiphon برنامه جدا هستند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                enabled = name.isNotBlank() && validPort && (!needsInner || protocol == "wg-over-masque" || innerEndpoint.isBlank() || ':' in innerEndpoint),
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
