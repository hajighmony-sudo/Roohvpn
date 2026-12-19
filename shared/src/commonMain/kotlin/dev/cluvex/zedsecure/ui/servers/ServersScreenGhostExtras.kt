@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.zedsecure.ui.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.domain.config.VpnProfile

/**
 * Extra UI for ServersScreen — GHOST MOD awareness, smarter filters, richer empty state.
 * Call from ServersScreen when wiring اتر-هوشمند features.
 */
object ServersGhostSupport {

    private val friendlyKeywords = listOf(
        "reality", "vless", "xtls", "vision", "xhttp", "hysteria",
        "sing-box", "singbox", "aether", "trojan", "wireguard", "amnezia",
    )

    fun isAntiDpiFriendly(profile: VpnProfile): Boolean {
        val blob = buildString {
            append(profile.name)
            append(' ')
            append(profile.type.name)
            append(' ')
            runCatching { append(profile.subscriptionId) }
        }.lowercase()
        return friendlyKeywords.any { it in blob }
    }

    fun matchesQuery(profile: VpnProfile, needle: String): Boolean {
        if (needle.isBlank()) return true
        val n = needle.trim().lowercase()
        if (n == "ghost" || n == "dpi" || n == "reality") {
            return isAntiDpiFriendly(profile)
        }
        val blob = (profile.name + " " + profile.type.name).lowercase()
        return n in blob
    }
}

/**
 * Compact banner under servers header when GHOST MOD is enabled.
 */
@Composable
fun GhostServersBanner(
    intensityLevel: String,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val levelLabel = when (intensityLevel.lowercase()) {
        "low", "کم" -> "کم"
        "high", "زیاد" -> "زیاد"
        "medium", "متوسط" -> "متوسط"
        else -> intensityLevel.ifBlank { "—" }
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "GHOST MOD فعال",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "شدت: $levelLabel — روی اتصال همه تونل‌ها اعمال می‌شود",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onOpenSettings != null) {
                TextButton(onClick = onOpenSettings) {
                    Text("تنظیمات")
                }
            }
        }
    }
}

@Composable
fun GhostFriendlyFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text("ضد DPI / Reality") },
        modifier = modifier,
    )
}

@Composable
fun GhostReadyBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Text(
            text = "DPI-ready",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            maxLines = 1,
        )
    }
}

/**
 * Stronger empty state with quick actions (caller provides clicks).
 */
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
        Text(
            text = "هنوز سروری ندارید",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "لینک اشتراک، QR، فایل کانفیگ یا افزودن دستی را امتحان کنید. با روشن بودن GHOST MOD، ضد DPI روی اتصال اعمال می‌شود.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = onPaste, label = { Text("از کلیپبورد") })
            AssistChip(onClick = onImportFile, label = { Text("از فایل") })
            AssistChip(onClick = onAddManual, label = { Text("دستی") })
        }
    }
}
