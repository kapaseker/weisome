package com.rocybyte.weisome.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Platform window actions consumed by the built-in title bar. */
class WindowControls(
    val maximized: () -> Boolean,
    val onClose: () -> Unit,
    val onMinimize: () -> Unit,
    val onToggleMaximized: () -> Unit,
)

/** Demo controls for hosts without a real window: close/minimize do nothing; maximize toggles local state. */
@Composable
fun rememberDemoWindowControls(): WindowControls {
    var maximized by remember { mutableStateOf(false) }
    return remember(maximized) {
        WindowControls(
            maximized = { maximized },
            onClose = {},
            onMinimize = {},
            onToggleMaximized = { maximized = !maximized },
        )
    }
}
