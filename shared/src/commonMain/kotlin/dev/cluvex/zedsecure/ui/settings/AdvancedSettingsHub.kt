package dev.cluvex.zedsecure.ui.settings

import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.shared.resources.Res
import dev.cluvex.zedsecure.shared.resources.*
import dev.cluvex.zedsecure.ui.platform.appVerticalScroll
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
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
    contentPadding: androidx.compose.foundation.layout.PaddingValues, modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().appVerticalScroll(rememberScrollState(), contentPadding).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsHero("GHOST MOD", reduceMotion = false)
        SettingsGroup {
            SettingsInfoRow(stringResource(Res.string.ghost_mod_not_ready_title),
                stringResource(Res.string.ghost_mod_not_ready_body))
        }
        Text("Source directory: ghost-mod/", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    }
}

private data class IconCatalogEntry(
    val drawable: DrawableResource, val nameFa: StringResource, val nameEn: StringResource,
)

@Composable
internal fun AppIconsPage(
    contentPadding: androidx.compose.foundation.layout.PaddingValues, modifier: Modifier = Modifier,
) {
    val icons = listOf(
        IconCatalogEntry(Res.drawable.icon_neon_iran, Res.string.icon_neon_iran_fa, Res.string.icon_neon_iran_en),
        IconCatalogEntry(Res.drawable.icon_rainbow_neon, Res.string.icon_rainbow_neon_fa, Res.string.icon_rainbow_neon_en),
        IconCatalogEntry(Res.drawable.icon_fluffy_orange, Res.string.icon_fluffy_orange_fa, Res.string.icon_fluffy_orange_en),
        IconCatalogEntry(Res.drawable.icon_ghost_blue, Res.string.icon_ghost_blue_fa, Res.string.icon_ghost_blue_en),
        IconCatalogEntry(Res.drawable.icon_crimson_hood, Res.string.icon_crimson_hood_fa, Res.string.icon_crimson_hood_en),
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
                    Image(painter = painterResource(entry.drawable), contentDescription = stringResource(entry.nameEn),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(104.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface))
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
