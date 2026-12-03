package com.rocybyte.weisome.widget

import androidx.compose.runtime.Composable

/** Wraps the title bar so dragging moves the host window; double-click invokes [onDoubleClick]. */
@Composable
internal expect fun PlatformWindowDraggableArea(
    onDoubleClick: () -> Unit,
    content: @Composable () -> Unit,
)
