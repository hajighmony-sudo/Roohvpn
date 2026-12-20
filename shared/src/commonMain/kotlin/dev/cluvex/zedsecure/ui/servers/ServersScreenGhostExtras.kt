@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.zedsecure.ui.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.core.ghost.GhostModHub
import dev.cluvex.zedsecure.core.ghost.GhostModSnapshot
import dev.cluvex.zedsecure.domain.config.VpnProfile
import kotlinx.coroutines.launch

object ServersGhostSupport {
    private val friendlyKeywords = listOf(
        "reality", "vless", "xtls", "vision", "xhttp", "hysteria",
        "sing-box", "singbox", "aether", "trojan", "wireguard", "amnezia",
        "decoy", "cdn",
    )

    private val iranianAppKeywords = listOf(
        "rubika", "digikala", "neshan", "torob", "shad", "snapp", "divar", "aparat", "bazaar",
    )

    fun isAntiDpiFriendly(profile: VpnProfile): Boolean {
        val blob = (profile.name + " " + profile.protocol).lowercase()
        return friendlyKeywords.any { it in blob }
    }

    fun looksIranianDecoyTagged(profile: VpnProfile): Boolean {
        val blob = profile.name.lowercase()
        return iranianAppKeywords.any { it in blob }
    }

    fun matchesQuery(profile: VpnProfile, needle: String): Boolean {
        if (needle.isBlank()) return true
        val n = needle.trim().lowercase()
        if (n in listOf("ghost", "dpi", "reality", "decoy")) return isAntiDpiFriendly(profile)
        if (n in listOf("ایرانی", "روبیکا", "iran", "morph")) return looksIranianDecoyTagged(profile) || isAntiDpiFriendly(profile)
        return n in (profile.name + " " + profile.protocol).lowercase()
    }
}

@Composable
fun GhostServersBanner(
    intensityLevel: String,
    decoySummary: String? = null,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var live by remember { mutableStateOf(GhostModHub.snapshot()) }
    var busy by remember { mutableStateOf(false) }
    val levelLabel = when (intensityLevel.lowercase()) {
        "low", "کم" -> "کم"
        "high", "زیاد" -> "زیاد"
        "medium", "متوسط" -> "متوسط"
        else -> intensityLevel.ifBlank { "—" }
    }
    val toneColor = when (live.tone) {
        "green" -> Color(0xFF1B8A4A)
        "yellow" -> Color(0xFFB8860B)
        "red" -> Color(0xFFC0392B)
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("GHOST MOD فعال", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "شدت تنظیم: $levelLabel · پروفایل ${live.profileFa}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onOpenSettings != null) {
                    TextButton(onClick = onOpenSettings) { Text("تنظیمات") }
                }
            }
            if (!decoySummary.isNullOrBlank()) {
                Text(decoySummary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(6.dp))
            Text("DPI: ${live.dpiFa} · لایه ${live.layerFa}", color = toneColor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(live.message, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (live.iranTime.isNotBlank()) {
                Text(live.iranTime, style = MaterialTheme.typography.labelSmall)
            }
            live.countrySummary?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            live.exitAdvice?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            live.dnsSummary?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(
                    onClick = {
                        if (busy) return@AssistChip
                        scope.launch {
                            busy = true
                            runCatching {
                                if (!live.enabled) GhostModHub.enable("auto")
                                GhostModHub.testDpi()
                            }
                            live = GhostModHub.snapshot()
                            busy = false
                        }
                    },
                    label = { Text(if (busy) "…" else "تست DPI") },
                )
                AssistChip(
                    onClick = {
                        if (busy) return@AssistChip
                        scope.launch {
                            busy = true
                            runCatching { GhostModHub.scanCountries() }
                            live = GhostModHub.snapshot()
                            busy = false
                        }
                    },
                    label = { Text("کشورها") },
                )
                AssistChip(
                    onClick = {
                        if (busy) return@AssistChip
                        scope.launch {
                            busy = true
                            runCatching { GhostModHub.checkDns() }
                            live = GhostModHub.snapshot()
                            busy = false
                        }
                    },
                    label = { Text("DNS") },
                )
            }
        }
    }
}

@Composable
fun GhostFriendlyFilterChip(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilterChip(selected = selected, onClick = onClick, label = { Text("ضد DPI / Decoy") }, modifier = modifier)
}

@Composable
fun GhostReadyBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Text("DPI-ready", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), maxLines = 1)
    }
}

@Composable
fun ServersEmptyStateEnhanced(
    onPaste: () -> Unit,
    onImportFile: () -> Unit,
    onAddManual: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("هنوز سروری ندارید", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "لینک، فایل یا افزودن دستی. با GHOST می‌توانید Decoy اپ ایرانی و مسیر CDN-style را روی اتصال اعمال کنید.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = onPaste, label = { Text("کلیپبورد") })
            AssistChip(onClick = onImportFile, label = { Text("فایل") })
            AssistChip(onClick = onAddManual, label = { Text("دستی") })
        }
    }
}

@Suppress("unused")
private fun snapshotTonePreview(s: GhostModSnapshot) = s.tone
