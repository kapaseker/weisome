package com.rocybyte.weisome.widget

import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import com.rocybyte.weisome.ui.WeiSomeColors
import com.rocybyte.weisome.ui.WeiSomeSizes
import com.rocybyte.weisome.ui.WeiSomeSpacing
import com.rocybyte.weisome.ui.WeiSomeTypography
import com.rocybyte.weisome.ui.weiSomeRipple

/** Renders a solid primary action or a red confirmation for a destructive action. */
@Composable
internal fun WeiSomePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Painter? = null,
    destructive: Boolean = false,
) = WeiSomeButton(text, onClick, modifier, enabled, icon, emphasized = true, destructive = destructive)

/** Renders a quiet text action that gains a neutral fill on hover. */
@Composable
internal fun WeiSomeSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Painter? = null,
) = WeiSomeButton(text, onClick, modifier, enabled, icon, emphasized = false)

/** Renders the shared action states with an optional leading icon. */
@Composable
private fun WeiSomeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    icon: Painter?,
    emphasized: Boolean,
    destructive: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val color = when {
        destructive -> WeiSomeColors.onError
        emphasized -> WeiSomeColors.onPrimary
        else -> WeiSomeColors.onSurfaceVariant
    }
    Row(
        modifier = modifier
            .heightIn(min = WeiSomeSizes.controlHeight)
            .alpha(if (enabled) 1f else 0.4f)
            .weiSomeControlSurface(
                interactionSource,
                enabled = enabled,
                destructive = destructive,
                primaryAction = emphasized,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = if (destructive || emphasized) weiSomeRipple(color) else LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = WeiSomeSpacing.stackSmall, vertical = WeiSomeSpacing.stackExtraSmall),
        horizontalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackExtraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(WeiSomeSizes.iconSmall),
                colorFilter = ColorFilter.tint(color),
            )
        }
        WeiSomeText(text = text, style = WeiSomeTypography.labelSmall, color = color)
    }
}
