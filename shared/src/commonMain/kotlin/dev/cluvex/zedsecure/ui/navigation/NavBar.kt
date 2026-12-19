@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.cluvex.zedsecure.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.domain.model.NavBarStyle
import dev.cluvex.zedsecure.ui.onboarding.TourTargets
import dev.cluvex.zedsecure.ui.onboarding.tourTarget
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ZedNavBar(
    style: NavBarStyle,
    tabs: List<TopDestination>,
    current: TopDestination,
    onSelect: (TopDestination) -> Unit,
    onSettingsLongPress: () -> Unit = {},
) {
    ProvideSettingsLongPressTimeout {
        when (style) {
            NavBarStyle.FloatingPill, NavBarStyle.Dock -> FloatingPillBar(tabs, current, onSelect, false, onSettingsLongPress)
            NavBarStyle.CompactDock -> FloatingPillBar(tabs, current, onSelect, true, onSettingsLongPress)
            NavBarStyle.ExpressivePill -> ExpressivePillBar(tabs, current, onSelect, onSettingsLongPress)
            NavBarStyle.FullBar -> MaterialBar(tabs, current, onSelect, false, onSettingsLongPress)
            NavBarStyle.Underline -> MaterialBar(tabs, current, onSelect, true, onSettingsLongPress)
            NavBarStyle.Minimal -> MinimalBar(tabs, current, onSelect, onSettingsLongPress)
        }
    }
}

@Composable
private fun FloatingPillBar(tabs: List<TopDestination>, current: TopDestination, onSelect: (TopDestination) -> Unit,
    compact: Boolean, onSettingsLongPress: () -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
        HorizontalFloatingToolbar(expanded = true, colors = FloatingToolbarDefaults.standardFloatingToolbarColors()) {
            tabs.forEach { dest ->
                NavPill(dest, current == dest, compact, { onSelect(dest) }, onSettingsLongPress,
                    Modifier.tourTarget(TourTargets.nav(dest.name)))
            }
        }
    }
}

@Composable
private fun ExpressivePillBar(tabs: List<TopDestination>, current: TopDestination, onSelect: (TopDestination) -> Unit,
    onSettingsLongPress: () -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                tabs.forEach { dest ->
                    val selected = current == dest
                    val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        label = "exp-bg")
                    val fg by animateColorAsState(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "exp-fg")
                    Surface(
                        modifier = Modifier.tourTarget(TourTargets.nav(dest.name)).then(
                            if (dest == TopDestination.Settings) Modifier.combinedClickable(role = Role.Tab,
                                onClick = { onSelect(dest) }, onLongClick = onSettingsLongPress)
                            else Modifier.clickable(role = Role.Tab) { onSelect(dest) }
                        ),
                        shape = CircleShape, color = bg, contentColor = fg,
                    ) {
                        Row(Modifier.padding(horizontal = if (selected) 14.dp else 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(dest.icon), contentDescription = stringResource(dest.labelRes),
                                modifier = Modifier.size(22.dp))
                            AnimatedContent(selected, label = "exp-label") { show ->
                                if (show) Row {
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(dest.labelRes), style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                } else Spacer(Modifier.width(0.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialBar(tabs: List<TopDestination>, current: TopDestination, onSelect: (TopDestination) -> Unit,
    underline: Boolean, onSettingsLongPress: () -> Unit) {
    NavigationBar {
        tabs.forEach { dest ->
            val selected = current == dest
            if (dest == TopDestination.Settings) {
                Column(Modifier.weight(1f).fillMaxHeight().tourTarget(TourTargets.nav(dest.name))
                    .semantics { this.selected = selected }
                    .combinedClickable(role = Role.Tab, onClick = { onSelect(dest) }, onLongClick = onSettingsLongPress)
                    .padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (underline) {
                        Box(Modifier.width(24.dp).height(3.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent))
                        Spacer(Modifier.height(6.dp))
                    }
                    Icon(painterResource(dest.icon), contentDescription = stringResource(dest.labelRes),
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(dest.labelRes), color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            } else {
                NavigationBarItem(modifier = Modifier.tourTarget(TourTargets.nav(dest.name)), selected = selected,
                    onClick = { onSelect(dest) },
                    icon = {
                        if (underline) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.width(24.dp).height(3.dp).clip(RoundedCornerShape(2.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent))
                            Spacer(Modifier.height(6.dp))
                            Icon(painterResource(dest.icon), contentDescription = null)
                        } else Icon(painterResource(dest.icon), contentDescription = null)
                    },
                    label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                    colors = if (underline) androidx.compose.material3.NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
                        else androidx.compose.material3.NavigationBarItemDefaults.colors())
            }
        }
    }
}

@Composable
private fun MinimalBar(tabs: List<TopDestination>, current: TopDestination, onSelect: (TopDestination) -> Unit,
    onSettingsLongPress: () -> Unit) {
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        tabs.forEach { dest ->
            val selected = current == dest
            val tint by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "min-tint")
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.tourTarget(TourTargets.nav(dest.name))) {
                if (dest == TopDestination.Settings) {
                    Box(Modifier.size(48.dp).clip(CircleShape).combinedClickable(role = Role.Tab,
                        onClick = { onSelect(dest) }, onLongClick = onSettingsLongPress), contentAlignment = Alignment.Center) {
                        Icon(painterResource(dest.icon), contentDescription = stringResource(dest.labelRes), tint = tint,
                            modifier = Modifier.size(24.dp))
                    }
                } else {
                    IconButton(onClick = { onSelect(dest) }) {
                        Icon(painterResource(dest.icon), contentDescription = stringResource(dest.labelRes), tint = tint,
                            modifier = Modifier.size(24.dp))
                    }
                }
                Box(Modifier.size(5.dp).clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent))
            }
        }
    }
}

@Composable
private fun NavPill(destination: TopDestination, selected: Boolean, compact: Boolean, onClick: () -> Unit,
    onSettingsLongPress: () -> Unit, modifier: Modifier = Modifier) {
    val iconSize by animateDpAsState(when {
        compact -> if (selected) 21.dp else 19.dp
        selected -> 25.dp
        else -> 22.dp
    }, animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(), label = "nav-icon-size")
    AnimatedContent(targetState = selected,
        transitionSpec = { (scaleIn(initialScale = 0.85f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.85f) + fadeOut()) },
        label = "nav-pill", modifier = modifier) { isSelected ->
        if (destination == TopDestination.Settings) {
            Box(Modifier.size(if (compact) 38.dp else 48.dp).clip(CircleShape)
                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .combinedClickable(role = Role.Tab, onClick = onClick, onLongClick = onSettingsLongPress),
                contentAlignment = Alignment.Center) {
                Icon(painterResource(destination.icon), contentDescription = stringResource(destination.labelRes),
                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(iconSize))
            }
        } else {
            val sizeMod = if (compact) Modifier.size(38.dp) else Modifier
            if (isSelected) FilledIconButton(onClick = onClick, modifier = sizeMod) {
                Icon(painterResource(destination.icon), contentDescription = stringResource(destination.labelRes), modifier = Modifier.size(iconSize))
            } else IconButton(onClick = onClick, modifier = sizeMod) {
                Icon(painterResource(destination.icon), contentDescription = stringResource(destination.labelRes), modifier = Modifier.size(iconSize))
            }
        }
    }
}
