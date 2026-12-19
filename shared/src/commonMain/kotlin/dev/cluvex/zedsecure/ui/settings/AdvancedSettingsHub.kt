package dev.cluvex.zedsecure.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.domain.model.AppSettings
import dev.cluvex.zedsecure.shared.resources.Res
import dev.cluvex.zedsecure.shared.resources.*
import dev.cluvex.zedsecure.ui.platform.appVerticalScroll
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AdvancedSettingsHubPage(
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
    modifier: Modifier = Modifier,
    onOpen: (SettingsPage) -> Unit,
) {
    Column(
        modifier.fillMaxWidth().appVerticalScroll(rememberScrollState(), contentPadding).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHero(stringResource(Res.string.advanced_hub_title), reduceMotion = false)
        Text(stringResource(Res.string.advanced_hub_subtitle), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
        HubTile(stringResource(Res.string.advanced_hub_ghost_title), stringResource(Res.string.advanced_hub_ghost_subtitle),
            SettingsArts.Core, featured = true, onClick = { onOpen(SettingsPage.GhostMod) },
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HubTile(stringResource(Res.string.advanced_hub_legacy_title), stringResource(Res.string.advanced_hub_legacy_subtitle),
                SettingsArts.Advanced, onClick = { onOpen(SettingsPage.Advanced) }, modifier = Modifier.weight(1f))
            HubTile(stringResource(Res.string.advanced_hub_icons_title), stringResource(Res.string.advanced_hub_icons_subtitle),
                SettingsArts.Appearance, onClick = { onOpen(SettingsPage.Icons) }, modifier = Modifier.weight(1f))
        }
        HubTile(stringResource(Res.string.advanced_hub_aether_title), stringResource(Res.string.advanced_hub_aether_subtitle),
            SettingsArts.Core, onClick = { onOpen(SettingsPage.Aether) },
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth())
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun HubTile(
    title: String, subtitle: String, art: SettingsArt, modifier: Modifier = Modifier,
    featured: Boolean = false, onClick: () -> Unit,
) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(if (featured) 28.dp else 22.dp),
        color = if (featured) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (featured) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        tonalElevation = if (featured) 2.dp else 0.dp) {
        Row(Modifier.padding(if (featured) 20.dp else 16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ArtBadge(art = art, size = if (featured) 54.dp else 42.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = if (featured) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = if (featured) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun GhostModEntryPage(
    settings: AppSettings,
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
    modifier: Modifier = Modifier,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
) {
    Column(
        modifier.fillMaxWidth().appVerticalScroll(rememberScrollState(), contentPadding).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHero("GHOST MOD", reduceMotion = false)
        SettingsGroup("GHOST MOD • سیاست سراسری هسته‌ها") {
            SettingsSwitchRow(
                title = "فعال‌سازی GHOST MOD",
                summary = "سیاست مشترک نشست را برای هسته‌های قابل‌پشتیبانی فعال می‌کند؛ قابلیت‌های اختصاصی هر هسته جداگانه ارزیابی می‌شوند.",
                checked = settings.ghostModEnabled,
                onCheckedChange = { enabled -> onUpdate { it.copy(ghostModEnabled = enabled) } },
            )
            SettingsListRow(
                title = "حالت اجرا",
                options = listOf("AUTOMATIC" to "خودکار", "MANUAL" to "دستی"),
                selected = settings.ghostModMode,
                enabled = settings.ghostModEnabled,
                onSelected = { value -> onUpdate { it.copy(ghostModMode = value) } },
            )
            SettingsListRow(
                title = "شدت سیاست",
                options = listOf("25" to "کم • ۲۵", "55" to "متوسط • ۵۵", "85" to "زیاد • ۸۵"),
                selected = when (settings.ghostModIntensity) { in 0..35 -> "25"; in 36..70 -> "55"; else -> "85" },
                enabled = settings.ghostModEnabled && !settings.ghostModIntensityLock,
                onSelected = { value -> onUpdate { it.copy(ghostModIntensity = value.toIntOrNull() ?: 55) } },
            )
            SettingsSwitchRow(
                title = "قفل شدت",
                summary = "از تغییر خودکار شدت در حالت خودکار جلوگیری می‌کند.",
                checked = settings.ghostModIntensityLock,
                enabled = settings.ghostModEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(ghostModIntensityLock = value) } },
            )
        }
        SettingsGroup("GHOST MOD • پروتکل و TLS") {
            SettingsSwitchRow(
                title = "Fragmentation برای هسته‌های سازگار",
                summary = "فقط روی مسیرهایی اعمال می‌شود که موتور مربوطه واقعاً از fragmentation پشتیبانی کند.",
                checked = settings.ghostModFragmentationEnabled,
                enabled = settings.ghostModEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(ghostModFragmentationEnabled = value) } },
            )
            SettingsSwitchRow(
                title = "uTLS fingerprint",
                summary = "فقط روی خروجی‌های TLS سازگار اعمال می‌شود؛ جایگزین تنظیمات Reality یا گواهی سرور نیست.",
                checked = settings.ghostModUtlsEnabled,
                enabled = settings.ghostModEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(ghostModUtlsEnabled = value) } },
            )
            SettingsListRow(
                title = "Fingerprint",
                options = listOf("chrome" to "Chrome", "firefox" to "Firefox", "safari" to "Safari", "android" to "Android", "edge" to "Edge"),
                selected = settings.ghostModUtlsFingerprint,
                enabled = settings.ghostModEnabled && settings.ghostModUtlsEnabled,
                onSelected = { value -> onUpdate { it.copy(ghostModUtlsFingerprint = value) } },
            )
            SettingsInfoRow(
                "سازگاری Aether",
                "در هسته Aether فقط presetهای Chrome و Firefox و presetهای داخلی همان هسته اعمال می‌شوند؛ Safari، Android و Edge در این نسخه به‌صورت خودکار به Chrome تبدیل نمی‌شوند و تنظیم پروفایل Aether حفظ می‌شود.",
            )
        }
        SettingsGroup("GHOST MOD • عملکرد و صف") {
            SettingsSwitchRow(
                title = "Zero-Copy policy",
                summary = "سطح بهینه‌سازی را به‌عنوان سیاست درخواست می‌کند؛ اجرای واقعی به قابلیت هسته و دستگاه وابسته است.",
                checked = settings.ghostModZeroCopyEnabled,
                enabled = settings.ghostModEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(ghostModZeroCopyEnabled = value) } },
            )
            SettingsListRow(
                title = "سطح Zero-Copy",
                options = listOf("auto" to "خودکار", "off" to "خاموش", "lean" to "Userspace Lean", "socket_hint" to "Socket Hint"),
                selected = settings.ghostModZeroCopyLevel,
                enabled = settings.ghostModEnabled && settings.ghostModZeroCopyEnabled,
                onSelected = { value -> onUpdate { it.copy(ghostModZeroCopyLevel = value) } },
            )
            SettingsSwitchRow(
                title = "مدیریت صف FQ-CoDel",
                summary = "سیاست صف در هسته‌هایی که کنترل صف را ارائه می‌کنند؛ در غیر این صورت غیرفعال گزارش می‌شود.",
                checked = settings.ghostModFqCodelEnabled,
                enabled = settings.ghostModEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(ghostModFqCodelEnabled = value) } },
            )
            SettingsListRow(
                title = "حالت مدیریت صف",
                options = listOf("auto" to "خودکار", "off" to "خاموش", "userspace" to "Userspace"),
                selected = settings.ghostModFqCodelMode,
                enabled = settings.ghostModEnabled && settings.ghostModFqCodelEnabled,
                onSelected = { value -> onUpdate { it.copy(ghostModFqCodelMode = value) } },
            )
            SettingsSwitchRow(
                title = "TCP_NODELAY policy",
                summary = "درخواست کاهش تأخیر ارسال برای سوکت‌هایی که کنترل آن‌ها در اختیار برنامه است.",
                checked = settings.ghostModTcpNoDelay,
                enabled = settings.ghostModEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(ghostModTcpNoDelay = value) } },
            )
            SettingsSwitchRow(
                title = "UDP batch I/O policy",
                summary = "درخواست I/O دسته‌ای؛ فقط در مسیرهایی که موتور آن را پشتیبانی کند.",
                checked = settings.ghostModUdpBatchIo,
                enabled = settings.ghostModEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(ghostModUdpBatchIo = value) } },
            )
            SettingsListRow(
                title = "حداکثر صف پشتیبان",
                options = listOf("30" to "۳۰ ms", "50" to "۵۰ ms", "100" to "۱۰۰ ms", "200" to "۲۰۰ ms"),
                selected = settings.ghostModMaxBacklogMs.toString(),
                enabled = settings.ghostModEnabled,
                onSelected = { value -> onUpdate { it.copy(ghostModMaxBacklogMs = value.toIntOrNull() ?: 50) } },
            )
            SettingsListRow(
                title = "سیاست حذف صف",
                options = listOf("fair" to "منصفانه", "codel_like" to "CoDel-like", "fifo" to "FIFO"),
                selected = settings.ghostModDropPolicy,
                enabled = settings.ghostModEnabled,
                onSelected = { value -> onUpdate { it.copy(ghostModDropPolicy = value) } },
            )
        }
        SettingsGroup("GHOST MOD • ماتریس پشتیبانی واقعی") {
            SettingsInfoRow(
                "Xray و SNI Spoof",
                "آداپتور Xray: Fragmentation و uTLS به‌صورت مشروط، فقط روی outbound و transport سازگار. SNI Spoof از همان مسیر Xray استفاده می‌کند.",
            )
            SettingsInfoRow(
                "sing-box",
                "آداپتور sing-box: TLS fragmentation، record_fragment و uTLS فقط روی outboundهای TLS سازگار. QUIC و Naive از این گزینه‌ها مستثنا هستند.",
            )
            SettingsInfoRow(
                "Aether و Aether Smart",
                "آداپتور Aether: fingerprint فقط روی MASQUE و فقط presetهای شناخته‌شده در CLI؛ Fragmentation فقط روی MASQUE/HTTP2. WireGuard خالص این تنظیمات TLS را دریافت نمی‌کند.",
            )
            SettingsInfoRow(
                "Cross-chain",
                "وضعیت هر عضو زنجیره جداگانه محاسبه می‌شود؛ عضو Xray، sing-box یا Aether فقط آداپتور خودش را دریافت می‌کند. خود زنجیره آداپتور عمومی تزریق نمی‌کند.",
            )
            SettingsInfoRow(
                "OpenConnect، Psiphon، Tor، SSH، DNS Tunnel و MasterDNS",
                "فقط چرخه شروع/پایان نشست مدیریت می‌شود؛ آداپتور پیکربندی اختصاصی GHOST برای این هسته‌ها در دسترس نیست.",
            )
            SettingsInfoRow(
                "IKEv2 سیستمی",
                "از مسیر VpnService و آداپتور GHOST خارج است؛ وضعیت این مسیر «پشتیبانی‌نشده» است.",
            )
            SettingsInfoRow(
                "قابلیت‌های پیاده‌سازی‌نشده",
                "Fake Packet، TTL/sequence/checksum manipulation، Desync، Decoy/Morphing، Covert Channel، Zero-Copy کرنل، eBPF و FQ-CoDel واقعی و TCP/UDP batch سراسری اجرا نمی‌شوند.",
            )
            SettingsInfoRow(
                "معنی وضعیت‌ها",
                "«پشتیبانی مشروط» یعنی فقط با پروتکل سازگار؛ «فقط چرخه نشست» یعنی تنظیمات موتور تغییر نمی‌کند؛ «واگذارشده» یعنی Cross-chain از آداپتور عضو استفاده می‌کند. روشن بودن یک گزینه به معنی اجرای آن نیست.",
            )
        }
        SettingsGroup("GHOST ZX • تشخیص و تطبیق") {
            SettingsSwitchRow(
                title = "فعال‌سازی پایش هوشمند",
                summary = "پس از برقراری تونل، وضعیت دسترسی و نشانه‌های احتمالی اختلال را به‌صورت دوره‌ای بررسی می‌کند.",
                checked = settings.ghostZxEnabled,
                onCheckedChange = { enabled ->
                    onUpdate { current ->
                        current.copy(
                            ghostZxEnabled = enabled,
                            ghostZxContentGuardEnabled = if (enabled) current.ghostZxContentGuardEnabled else false,
                        )
                    }
                },
            )
            SettingsListRow(
                title = "پروفایل شبکه",
                options = listOf(
                    "auto" to "خودکار",
                    "iran_mobile" to "ایران • موبایل",
                    "iran_home" to "ایران • خانگی",
                    "russia" to "روسیه",
                    "china" to "چین",
                    "custom" to "سفارشی",
                ),
                selected = settings.ghostZxProfileId,
                enabled = settings.ghostZxEnabled,
                onSelected = { value -> onUpdate { it.copy(ghostZxProfileId = value) } },
            )
        }
        SettingsGroup("محافظت اختیاری") {
            SettingsSwitchRow(
                title = "محافظت محتوایی",
                summary = "قواعد مسدودسازی دامنه را پیش از قوانین مسیریابی کاربر اعمال می‌کند.",
                checked = settings.ghostZxContentGuardEnabled,
                enabled = settings.ghostZxEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(ghostZxContentGuardEnabled = value) } },
            )
        }
        SettingsGroup("آزمایش‌های دستی") {
            SettingsActionRow(
                title = "تشخیص مجدد DPI",
                summary = "یک دور پروب HTTPS اجرا و نتیجه را در گزارش‌ها ثبت می‌کند.",
                onClick = {
                    onUpdate { it.copy(ghostZxCommand = "detect", ghostZxCommandId = it.ghostZxCommandId + 1L) }
                },
            )
            SettingsActionRow(
                title = "بررسی سلامت DNS",
                summary = "وضعیت resolve چند میزبان آزمایشی را بررسی می‌کند.",
                onClick = {
                    onUpdate { it.copy(ghostZxCommand = "dns", ghostZxCommandId = it.ghostZxCommandId + 1L) }
                },
            )
            SettingsActionRow(
                title = "اسکن کشورها",
                summary = "تأخیر و دسترسی endpointهای کاتالوگ را اندازه می‌گیرد؛ ممکن است دیتای بیشتری مصرف کند.",
                onClick = {
                    onUpdate { it.copy(ghostZxCommand = "countries", ghostZxCommandId = it.ghostZxCommandId + 1L) }
                },
            )
            SettingsActionRow(
                title = "ساخت پیشنهاد ترافیک پوششی",
                summary = "فقط برنامه و مقصدهای پیشنهادی می‌سازد و هیچ ترافیکی ارسال نمی‌کند.",
                onClick = {
                    onUpdate { it.copy(ghostZxCommand = "plan", ghostZxCommandId = it.ghostZxCommandId + 1L) }
                },
            )
            SettingsActionRow(
                title = "نمایش راهنمای لایهٔ فعال",
                summary = "hintهای فعلی را در گزارش‌ها می‌نویسد؛ به معنی اعمال‌شدن آن‌ها در موتور نیست.",
                onClick = {
                    onUpdate { it.copy(ghostZxCommand = "hints", ghostZxCommandId = it.ghostZxCommandId + 1L) }
                },
            )
        }
        SettingsGroup {
            SettingsInfoRow(
                "اجرای ابزارها",
                "برای اجرای آزمایش‌ها تونل را متصل نگه دارید. نتیجه‌ها در گزارش‌های برنامه ثبت می‌شوند؛ اسکن کشورها فقط با درخواست شما اجرا می‌شود.",
            )
            SettingsInfoRow(
                "دقت و مسیر آزمون",
                "پروب‌های DPI و DNS از اتصال شبکهٔ خود برنامه اجرا می‌شوند. چون UID برنامه برای جلوگیری از حلقهٔ تونل از TUN مستثنا است، این نتایج وضعیت اتصال پایهٔ دستگاه را می‌سنجند؛ نه صحت قطعی مسیر ترافیک کاربران داخل VPN. تشخیص DPI نیز heuristic است و مسدودبودن سایت آزمایشی می‌تواند نتیجه را بدبینانه کند.",
            )
            SettingsInfoRow(
                "مرزهای اجرایی",
                "قواعد محافظت محتوایی در مسیرهای Xray و زنجیره‌های مبتنی بر Xray اعمال می‌شوند. پروفایل‌های fake-packet و desync در این بسته فقط راهنما هستند؛ این ZIP تزریق بسته یا تولید ترافیک جعلی پیاده‌سازی نمی‌کند.",
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

private data class IconCatalogEntry(
    val nameFa: StringResource, val nameEn: StringResource,
)

@Composable
internal fun AppIconsPage(
    contentPadding: androidx.compose.foundation.layout.PaddingValues, modifier: Modifier = Modifier,
) {
    val icons = listOf(
        IconCatalogEntry(Res.string.icon_neon_iran_fa, Res.string.icon_neon_iran_en),
        IconCatalogEntry(Res.string.icon_rainbow_neon_fa, Res.string.icon_rainbow_neon_en),
        IconCatalogEntry(Res.string.icon_fluffy_orange_fa, Res.string.icon_fluffy_orange_en),
        IconCatalogEntry(Res.string.icon_ghost_blue_fa, Res.string.icon_ghost_blue_en),
        IconCatalogEntry(Res.string.icon_crimson_hood_fa, Res.string.icon_crimson_hood_en),
    )
    Column(modifier.fillMaxWidth().appVerticalScroll(rememberScrollState(), contentPadding).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsHero(stringResource(Res.string.app_icons_page_title), reduceMotion = false)
        Text(stringResource(Res.string.app_icons_page_subtitle), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
        icons.forEach { entry ->
            Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Surface(
                        modifier = Modifier.size(104.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(stringResource(entry.nameEn).take(1), style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(stringResource(entry.nameFa), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(entry.nameEn), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
