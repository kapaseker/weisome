package com.rocybyte.weisome.widget

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.LocalAwtWindow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.WindowScope

/** Desktop title-bar drag region with non-consuming double-click detection. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun PlatformWindowDraggableArea(
    onDoubleClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    // WindowDraggableArea became a WindowScope extension in Compose 1.13; rebuild the scope from the AWT window.
    val hostWindow: java.awt.Window = LocalAwtWindow.current ?: run {
        Box(modifier = Modifier.fillMaxWidth().windowDoubleClick(onDoubleClick)) {
            content()
        }
        return
    }
    val scope = remember(hostWindow) {
        object : WindowScope {
            override val window = hostWindow
        }
    }
    with(scope) {
        WindowDraggableArea {
            Box(modifier = Modifier.fillMaxWidth().windowDoubleClick(onDoubleClick)) {
                content()
            }
        }
    }
}

/**
 * Observes double clicks on the draggable strip without consuming presses:
 * button clicks reach this node already consumed, and drags are excluded by movement.
 */
private fun Modifier.windowDoubleClick(onDoubleTap: () -> Unit): Modifier = pointerInput(onDoubleTap) {
    val timeoutMillis = viewConfiguration.doubleTapTimeoutMillis
    var lastTapUptime = 0L
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var moved = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull() ?: break
            if (change.position != change.previousPosition) moved = true
            if (!change.pressed) {
                if (!change.isConsumed && !moved) {
                    val upTime = System.currentTimeMillis()
                    if (upTime - lastTapUptime <= timeoutMillis) {
                        onDoubleTap()
                        lastTapUptime = 0L
                    } else {
                        lastTapUptime = upTime
                    }
                }
                break
            }
        }
    }
}
