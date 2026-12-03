package com.rocybyte.weisome.widget

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.generated.resources.ic_window_close
import com.rocybyte.weisome.generated.resources.ic_window_maximize
import com.rocybyte.weisome.generated.resources.ic_window_minimize
import com.rocybyte.weisome.generated.resources.ic_window_restore
import com.rocybyte.weisome.generated.resources.window_close
import com.rocybyte.weisome.generated.resources.window_maximize
import com.rocybyte.weisome.generated.resources.window_minimize
import com.rocybyte.weisome.generated.resources.window_restore
import com.rocybyte.weisome.settings.WindowControlsPosition
import com.rocybyte.weisome.ui.WeiSomeColors
import com.rocybyte.weisome.ui.WeiSomeSizes
import com.rocybyte.weisome.ui.WeiSomeSpacing
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** One of the three title-bar controls, in the order it should be rendered. */
internal enum class TitleBarControl { Close, Minimize, Maximize }

/** Close always sits at the outer edge: right uses the Windows order, left the macOS order. */
internal fun windowControlOrder(position: WindowControlsPosition): List<TitleBarControl> =
    when (position) {
        WindowControlsPosition.Left -> listOf(
            TitleBarControl.Close,
            TitleBarControl.Minimize,
            TitleBarControl.Maximize,
        )
        WindowControlsPosition.Right -> listOf(
            TitleBarControl.Minimize,
            TitleBarControl.Maximize,
            TitleBarControl.Close,
        )
    }

/** Flat title-bar strip with the three window controls; expects a draggable parent. */
@Composable
internal fun WindowTitleBar(
    maximized: Boolean,
    controlsPosition: WindowControlsPosition,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximized: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(WeiSomeSizes.controlHeight)
            .background(WeiSomeColors.background),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (controlsPosition == WindowControlsPosition.Right) {
            Arrangement.spacedBy(0.dp, Alignment.End)
        } else {
            Arrangement.spacedBy(0.dp, Alignment.Start)
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = WeiSomeSpacing.unit),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            windowControlOrder(controlsPosition).forEach { control ->
                when (control) {
                    TitleBarControl.Close -> WindowControlButton(
                        icon = Res.drawable.ic_window_close,
                        description = stringResource(Res.string.window_close),
                        onClick = onClose,
                    )
                    TitleBarControl.Minimize -> WindowControlButton(
                        icon = Res.drawable.ic_window_minimize,
                        description = stringResource(Res.string.window_minimize),
                        onClick = onMinimize,
                    )
                    TitleBarControl.Maximize -> WindowControlButton(
                        icon = if (maximized) {
                            Res.drawable.ic_window_restore
                        } else {
                            Res.drawable.ic_window_maximize
                        },
                        description = stringResource(
                            if (maximized) Res.string.window_restore else Res.string.window_maximize,
                        ),
                        onClick = onToggleMaximized,
                    )
                }
            }
        }
    }
}

/** Renders a 32dp flat control with a 16dp glyph and the shared quiet-button hover fill. */
@Composable
private fun WindowControlButton(
    icon: DrawableResource,
    description: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .size(32.dp)
            .semantics { contentDescription = description }
            .weiSomeControlSurface(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(WeiSomeSizes.iconSmall),
            colorFilter = ColorFilter.tint(WeiSomeColors.onSurfaceVariant),
        )
    }
}
