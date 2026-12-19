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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.domain.config.VpnProfile

object ServersGhostSupport {
    private val friendlyKeywords = listOf(
        "reality", "vless", "xtls", "vision", "xhttp", "hysteria",
        "sing-box", "singbox", "aether", "trojan", "wireguard", "amnezia",
        "decoy", "cdn", "cloudflare",
    )

    private val iranianAppKeywords = listOf(
        "rubika", "digikala", "neshan", "torob", "shad", "snapp", "divar", "aparat", "bazaar",
    )

    fun isAntiDpiFriendly(profile: VpnProfile): Boolean {
        val blob = (profile.name + " " + profile.type.name).lowercase()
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
        return n in (profile.name + " " + profile.type.name).lowercase()
    }
}

@Composable
fun GhostServersBanner(
    intensityLevel: String,
    decoySummary: String? = null,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val levelLabel = when (intensityLevel.lowercase()) {
        "low", "کم" -> "کم"
        "high", "زیاد" -> "زیاد"
        "medium", "متوسط" -> "متوسط"
        else -> intensityLevel.ifBlank { "—" }
    }
    val subtitle = buildString {
        append("شدت: "); append(levelLabel)
        if (!decoySummary.isNullOrBlank()) {
            append(" · "); append(decoySummary)
        } else {
            append(" — روی اتصال همه تونل‌ها اعمال می‌شود")
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("GHOST MOD فعال", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (onOpenSettings != null) {
                TextButton(onClick = onOpenSettings) { Text("تنظیمات") }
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
