package dev.cluvex.zedsecure.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration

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
