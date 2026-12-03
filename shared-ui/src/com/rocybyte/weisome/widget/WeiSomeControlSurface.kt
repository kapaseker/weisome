package com.rocybyte.weisome.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import com.rocybyte.weisome.ui.WeiSomeBorders
import com.rocybyte.weisome.ui.WeiSomeColors
import com.rocybyte.weisome.ui.WeiSomeShapes

/** Applies the control's surface and keyboard focus outline before its clickable modifier. */
@Composable
internal fun Modifier.weiSomeControlSurface(
    interactionSource: MutableInteractionSource,
    active: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
): Modifier {
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val showFocus = enabled && focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val fill = when {
        destructive && enabled && hovered -> WeiSomeColors.error.copy(alpha = 0.9f)
        destructive -> WeiSomeColors.error
        active && enabled && hovered -> WeiSomeColors.primaryFixedDim
        active -> WeiSomeColors.primaryFixed
        enabled && hovered -> WeiSomeColors.surfaceContainerLow
        else -> Color.Transparent
    }
    val shape = WeiSomeShapes.default
    return clip(shape)
        .background(fill)
        .then(
            if (showFocus) Modifier.border(WeiSomeBorders.focusBorder, WeiSomeColors.primary, shape)
            else Modifier,
        )
}
