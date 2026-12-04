package com.rocybyte.weisome.widget

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import com.rocybyte.weisome.ui.WeiSomeColors
import com.rocybyte.weisome.ui.WeiSomeShapes
import com.rocybyte.weisome.ui.WeiSomeSizes
import com.rocybyte.weisome.ui.WeiSomeSpacing
import com.rocybyte.weisome.ui.weiSomeRipple
import com.rocybyte.weisome.ui.WeiSomeTypography
import kotlinx.coroutines.delay

/** Renders a quiet icon action with a localized tooltip and keyboard focus. */
@Composable
internal fun MediumIconButton(
    onClick: () -> Unit,
    painter: Painter,
    contentDescription: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) = WeiSomeIconButton(onClick, painter, contentDescription, enabled, modifier)

/** Renders a solid primary icon action with contrasting content and press feedback. */
@Composable
internal fun WeiSomePrimaryIconButton(
    onClick: () -> Unit,
    painter: Painter,
    contentDescription: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) = WeiSomeIconButton(onClick, painter, contentDescription, enabled, modifier, primaryAction = true)

/** Renders one mutually exclusive icon choice, preserving its selection semantics and tint. */
@Composable
internal fun WeiSomeRadioIconButton(
    onClick: () -> Unit,
    painter: Painter,
    contentDescription: String,
    selected: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) = WeiSomeIconButton(onClick, painter, contentDescription, enabled, modifier, selected = selected)

/** Renders a 40dp icon action with a localized name, ripple, and keyboard focus. */
@Composable
private fun WeiSomeIconButton(
    onClick: () -> Unit,
    painter: Painter,
    contentDescription: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    primaryAction: Boolean = false,
    selected: Boolean? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val wantsTooltip = enabled && hovered
    var tooltipReady by remember { mutableStateOf(false) }
    LaunchedEffect(wantsTooltip) {
        tooltipReady = false
        if (wantsTooltip) {
            delay(500)
            tooltipReady = true
        }
    }

    val color = when {
        primaryAction -> WeiSomeColors.onPrimary
        selected == true -> WeiSomeColors.primary
        else -> WeiSomeColors.onSurfaceVariant
    }
    Box(modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(WeiSomeSizes.controlHeight)
                .alpha(if (enabled) 1f else 0.4f)
                .weiSomeControlSurface(
                    interactionSource,
                    selected = selected == true,
                    enabled = enabled,
                    primaryAction = primaryAction,
                )
                .semantics { if (selected != null) this.selected = selected }
                .clickable(
                    interactionSource = interactionSource,
                    indication = if (primaryAction) weiSomeRipple(color) else LocalIndication.current,
                    enabled = enabled,
                    role = if (selected == null) Role.Button else Role.RadioButton,
                    onClick = onClick,
                ),
        ) {
            Image(
                painter = painter,
                contentDescription = contentDescription,
                modifier = Modifier.size(WeiSomeSizes.iconMedium),
                colorFilter = ColorFilter.tint(color),
            )
        }
        if (wantsTooltip && tooltipReady) {
            val offset = with(LocalDensity.current) {
                (WeiSomeSizes.controlHeight + WeiSomeSpacing.stackExtraSmall).roundToPx()
            }
            Popup(alignment = Alignment.TopCenter, offset = IntOffset(0, offset)) {
                WeiSomeText(
                    text = contentDescription,
                    style = WeiSomeTypography.labelSmall,
                    color = WeiSomeColors.inverseOnSurface,
                    modifier = Modifier.background(WeiSomeColors.inverseSurface, WeiSomeShapes.small)
                        .padding(horizontal = WeiSomeSpacing.unit, vertical = WeiSomeSpacing.stackExtraSmall),
                )
            }
        }
    }
}
