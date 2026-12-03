package com.rocybyte.weisome.widget

import androidx.compose.runtime.Composable

/** Browser hosts have no window to drag; the region renders its content unchanged. */
@Composable
internal actual fun PlatformWindowDraggableArea(
    onDoubleClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    content()
}
