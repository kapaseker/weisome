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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import com.rocybyte.weisome.ui.WeiSomeBorders
import com.rocybyte.weisome.ui.WeiSomeColors
import com.rocybyte.weisome.ui.WeiSomeShapes

/** Applies the control's surface and keyboard focus outline before its clickable modifier. */
@Composable
internal fun Modifier.weiSomeControlSurface(
    interactionSource: MutableInteractionSource,
    selected: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
    primaryAction: Boolean = false,
): Modifier {
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val showFocus = enabled && focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val fill = when {
        destructive && enabled && hovered -> WeiSomeColors.error.copy(alpha = 0.9f)
        destructive -> WeiSomeColors.error
        primaryAction && enabled && hovered -> lerp(WeiSomeColors.primary, Color.Black, 0.08f)
        primaryAction -> WeiSomeColors.primary
        selected && enabled && hovered -> WeiSomeColors.primaryFixedDim
        selected -> WeiSomeColors.primaryFixed
        enabled && hovered -> WeiSomeColors.surfaceContainerLow
        else -> Color.Transparent
    }
    val shape = WeiSomeShapes.default
    return clip(shape)
        .background(fill)
        .then(
            if (showFocus) Modifier.border(
                WeiSomeBorders.focusBorder,
                if (destructive) WeiSomeColors.onError else if (primaryAction) WeiSomeColors.onPrimary else WeiSomeColors.primary,
                shape,
            )
            else Modifier,
        )
}
