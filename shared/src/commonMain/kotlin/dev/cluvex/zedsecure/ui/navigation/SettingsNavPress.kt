package dev.cluvex.zedsecure.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.Role

@Composable
internal fun ProvideSettingsLongPressTimeout(content: @Composable () -> Unit) {
    val parent = LocalViewConfiguration.current
    val settingsTimeout = remember(parent) {
        object : ViewConfiguration by parent {
            override val longPressTimeoutMillis: Long = 2_000L
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides settingsTimeout, content = content)
}

internal fun Modifier.settingsTabGesture(
    isSettings: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
): Modifier = if (isSettings) {
    combinedClickable(role = Role.Tab, onClick = onClick, onLongClick = onLongPress)
} else {
    clickable(role = Role.Tab, onClick = onClick)
}
