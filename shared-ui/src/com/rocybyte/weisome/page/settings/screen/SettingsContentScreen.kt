package com.rocybyte.weisome.page.settings.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.generated.resources.about
import com.rocybyte.weisome.generated.resources.app_version
import com.rocybyte.weisome.generated.resources.back
import com.rocybyte.weisome.generated.resources.custom_scale
import com.rocybyte.weisome.generated.resources.default_ui_scale
import com.rocybyte.weisome.generated.resources.device_default_scale
import com.rocybyte.weisome.generated.resources.ic_article_back
import com.rocybyte.weisome.generated.resources.ic_about
import com.rocybyte.weisome.generated.resources.ic_settings
import com.rocybyte.weisome.generated.resources.ic_text_scale
import com.rocybyte.weisome.generated.resources.ic_ui_scale
import com.rocybyte.weisome.generated.resources.ic_window_left
import com.rocybyte.weisome.generated.resources.ic_window_right
import com.rocybyte.weisome.generated.resources.preview
import com.rocybyte.weisome.generated.resources.preview_body
import com.rocybyte.weisome.generated.resources.preview_button
import com.rocybyte.weisome.generated.resources.preview_label
import com.rocybyte.weisome.generated.resources.preview_title
import com.rocybyte.weisome.generated.resources.reset_text_scale
import com.rocybyte.weisome.generated.resources.reset_ui_scale
import com.rocybyte.weisome.generated.resources.settings
import com.rocybyte.weisome.generated.resources.text_scale
import com.rocybyte.weisome.generated.resources.text_scale_load_failed
import com.rocybyte.weisome.generated.resources.text_scale_save_failed
import com.rocybyte.weisome.generated.resources.ui_scale
import com.rocybyte.weisome.generated.resources.ui_scale_load_failed
import com.rocybyte.weisome.generated.resources.ui_scale_save_failed
import com.rocybyte.weisome.generated.resources.window_controls
import com.rocybyte.weisome.generated.resources.window_controls_left
import com.rocybyte.weisome.generated.resources.window_controls_right
import com.rocybyte.weisome.page.settings.biz.TextScaleUiState
import com.rocybyte.weisome.page.settings.biz.UiScaleUiState
import com.rocybyte.weisome.page.settings.biz.displayScaleLabel
import com.rocybyte.weisome.page.settings.biz.scaledDensity
import com.rocybyte.weisome.settings.WindowControlsPosition
import com.rocybyte.weisome.settings.DisplayScaleSliderSteps
import com.rocybyte.weisome.settings.DefaultUiScale
import com.rocybyte.weisome.settings.MaximumDisplayScale
import com.rocybyte.weisome.settings.MinimumDisplayScale
import com.rocybyte.weisome.ui.WeiSomeBorders
import com.rocybyte.weisome.ui.WeiSomeColors
import com.rocybyte.weisome.ui.WeiSomeShapes
import com.rocybyte.weisome.ui.WeiSomeSizes
import com.rocybyte.weisome.ui.WeiSomeSpacing
import com.rocybyte.weisome.ui.WeiSomeTypography
import com.rocybyte.weisome.widget.MediumIconButton
import com.rocybyte.weisome.widget.WeiSomeRadioIconButton
import com.rocybyte.weisome.widget.WeiSomePrimaryButton
import com.rocybyte.weisome.widget.WeiSomeSecondaryButton
import com.rocybyte.weisome.widget.WeiSomeSlider
import com.rocybyte.weisome.widget.WeiSomeText
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** App version shown in the About section. shortcut: manually synced with publishing.version in jvm-app/module.yaml; upgrade when the build stamps it automatically. */
private const val AppVersion = "0.2.1"

/** Renders independent text and UI scale controls with focused previews. */
@Composable
internal fun SettingsContentScreen(
    textState: TextScaleUiState,
    uiState: UiScaleUiState,
    selectedTextScale: Float,
    systemDensity: Density,
    windowControlsPosition: WindowControlsPosition,
    onTextScaleChanged: (Float) -> Unit,
    onTextScaleChangeFinished: () -> Unit,
    onResetTextScale: () -> Unit,
    onUiScaleChanged: (Float) -> Unit,
    onUiScaleChangeFinished: () -> Unit,
    onResetUiScale: () -> Unit,
    onWindowControlsSelected: (WindowControlsPosition) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(start = WeiSomeSpacing.gutter, end = WeiSomeSpacing.gutter, bottom = WeiSomeSpacing.gutter),
        verticalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackSmall),
    ) {
        SettingsHeader(onBack)
        SettingsDivider()
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(bottom = WeiSomeSpacing.stackSmall),
            verticalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackMedium),
        ) {
            SettingsSection(stringResource(Res.string.text_scale), Res.drawable.ic_text_scale) {
                TextScaleSettings(
                    state = textState,
                    selectedScale = selectedTextScale,
                    onScaleChanged = onTextScaleChanged,
                    onScaleChangeFinished = onTextScaleChangeFinished,
                    onReset = onResetTextScale,
                )
            }
            SettingsSection(stringResource(Res.string.ui_scale), Res.drawable.ic_ui_scale) {
                UiScaleSettings(
                    state = uiState,
                    selectedTextScale = selectedTextScale,
                    systemDensity = systemDensity,
                    onScaleChanged = onUiScaleChanged,
                    onScaleChangeFinished = onUiScaleChangeFinished,
                    onReset = onResetUiScale,
                )
            }
            SettingsSection(
                stringResource(Res.string.window_controls),
                when (windowControlsPosition) {
                    WindowControlsPosition.Left -> Res.drawable.ic_window_left
                    WindowControlsPosition.Right -> Res.drawable.ic_window_right
                },
            ) {
                WindowControlsSettings(
                    position = windowControlsPosition,
                    onSelected = onWindowControlsSelected,
                )
            }
            SettingsSection(stringResource(Res.string.about), Res.drawable.ic_about) {
                WeiSomeText(
                    text = stringResource(Res.string.app_version, AppVersion),
                    style = WeiSomeTypography.bodyMedium,
                    color = WeiSomeColors.onSurfaceVariant,
                )
            }
        }
    }
}

/** Renders the left/right choice for the custom title-bar window buttons. */
@Composable
private fun WindowControlsSettings(
    position: WindowControlsPosition,
    onSelected: (WindowControlsPosition) -> Unit,
) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackExtraSmall)) {
        WeiSomeRadioIconButton(
            onClick = { onSelected(WindowControlsPosition.Left) },
            painter = painterResource(Res.drawable.ic_window_left),
            contentDescription = stringResource(Res.string.window_controls_left),
            selected = position == WindowControlsPosition.Left,
        )
        WeiSomeRadioIconButton(
            onClick = { onSelected(WindowControlsPosition.Right) },
            painter = painterResource(Res.drawable.ic_window_right),
            contentDescription = stringResource(Res.string.window_controls_right),
            selected = position == WindowControlsPosition.Right,
        )
    }
}

/** Separates the page header from the scrolling settings. */
@Composable
private fun SettingsDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(WeiSomeBorders.thin)
            .background(WeiSomeColors.surfaceContainerHigh),
    )
}

/** Groups a setting and its preview under a labeled, decorative function icon. */
@Composable
private fun SettingsSection(
    title: String,
    icon: DrawableResource,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(WeiSomeShapes.default)
            .background(WeiSomeColors.surfaceContainerLowest)
            .border(WeiSomeBorders.thin, WeiSomeColors.outlineVariant, WeiSomeShapes.default)
            .padding(WeiSomeSpacing.controlPadding),
        verticalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackSmall),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WeiSomeSpacing.unit),
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(WeiSomeSizes.iconMedium),
                colorFilter = ColorFilter.tint(WeiSomeColors.primary),
            )
            WeiSomeText(title, style = WeiSomeTypography.h3, modifier = Modifier.semantics { heading() })
        }
        content()
    }
}

/** Gives live samples a neutral inset surface inside their associated setting. */
private fun Modifier.settingsPreview(): Modifier = fillMaxWidth()
    .clip(WeiSomeShapes.default)
    .background(WeiSomeColors.surfaceContainerLow)
    .padding(WeiSomeSpacing.controlPadding)

/** Renders the text-scale slider, reset action, status, and typography preview. */
@Composable
private fun TextScaleSettings(
    state: TextScaleUiState,
    selectedScale: Float,
    onScaleChanged: (Float) -> Unit,
    onScaleChangeFinished: () -> Unit,
    onReset: () -> Unit,
) {
    val displayScale = state.previewScale ?: selectedScale
    WeiSomeText(
        text = if (state.userScale == null && state.previewScale == null) {
            stringResource(Res.string.device_default_scale, displayScaleLabel(displayScale))
        } else {
            stringResource(Res.string.custom_scale, displayScaleLabel(displayScale))
        },
        style = WeiSomeTypography.bodyMedium,
        color = WeiSomeColors.onSurfaceVariant,
    )
    WeiSomeSlider(
        value = displayScale,
        onValueChange = onScaleChanged,
        modifier = Modifier.fillMaxWidth(),
        valueRange = MinimumDisplayScale..MaximumDisplayScale,
        steps = DisplayScaleSliderSteps,
        onValueChangeFinished = onScaleChangeFinished,
    )
    WeiSomeSecondaryButton(
        text = stringResource(Res.string.reset_text_scale),
        onClick = onReset,
        enabled = state.userScale != null,
    )
    if (state.loadFailed) ErrorText(stringResource(Res.string.text_scale_load_failed))
    if (state.saveFailed) ErrorText(stringResource(Res.string.text_scale_save_failed))
    WeiSomeText(stringResource(Res.string.preview), style = WeiSomeTypography.labelSmall)
    Column(
        modifier = Modifier.settingsPreview(),
        verticalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackExtraSmall),
    ) {
        WeiSomeText(stringResource(Res.string.preview_title), style = WeiSomeTypography.h3)
        WeiSomeText(stringResource(Res.string.preview_body), style = WeiSomeTypography.bodyLarge)
        WeiSomeText(
            stringResource(Res.string.preview_label),
            style = WeiSomeTypography.labelSmall,
            color = WeiSomeColors.onSurfaceVariant,
        )
    }
}

/** Renders the UI-scale slider, reset action, status, and button-only preview. */
@Composable
private fun UiScaleSettings(
    state: UiScaleUiState,
    selectedTextScale: Float,
    systemDensity: Density,
    onScaleChanged: (Float) -> Unit,
    onScaleChangeFinished: () -> Unit,
    onReset: () -> Unit,
) {
    WeiSomeText(
        text = if (state.userScale == null && state.previewScale == DefaultUiScale) {
            stringResource(Res.string.default_ui_scale, displayScaleLabel(state.previewScale))
        } else {
            stringResource(Res.string.custom_scale, displayScaleLabel(state.previewScale))
        },
        style = WeiSomeTypography.bodyMedium,
        color = WeiSomeColors.onSurfaceVariant,
    )
    WeiSomeSlider(
        value = state.previewScale,
        onValueChange = onScaleChanged,
        modifier = Modifier.fillMaxWidth(),
        valueRange = MinimumDisplayScale..MaximumDisplayScale,
        steps = DisplayScaleSliderSteps,
        onValueChangeFinished = onScaleChangeFinished,
    )
    WeiSomeSecondaryButton(
        text = stringResource(Res.string.reset_ui_scale),
        onClick = onReset,
        enabled = state.userScale != null,
    )
    if (state.loadFailed) ErrorText(stringResource(Res.string.ui_scale_load_failed))
    if (state.saveFailed) ErrorText(stringResource(Res.string.ui_scale_save_failed))
    WeiSomeText(stringResource(Res.string.preview), style = WeiSomeTypography.labelSmall)
    UiScaleButtonPreview(
        textScale = selectedTextScale,
        uiScale = state.previewScale,
        systemDensity = systemDensity,
    )
}

/** Shows text and icon buttons at the pending UI scale without resizing the settings page. */
@Composable
private fun UiScaleButtonPreview(
    textScale: Float,
    uiScale: Float,
    systemDensity: Density,
) {
    Box(Modifier.settingsPreview()) {
        CompositionLocalProvider(LocalDensity provides scaledDensity(systemDensity, textScale, uiScale)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WeiSomePrimaryButton(text = stringResource(Res.string.preview_button), onClick = {})
                MediumIconButton(
                    onClick = {},
                    painter = painterResource(Res.drawable.ic_settings),
                    contentDescription = stringResource(Res.string.settings),
                )
            }
        }
    }
}

/** Renders the settings destination title and back action. */
@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackSmall),
    ) {
        MediumIconButton(
            onClick = onBack,
            painter = painterResource(Res.drawable.ic_article_back),
            contentDescription = stringResource(Res.string.back),
        )
        WeiSomeText(stringResource(Res.string.settings), style = WeiSomeTypography.h3)
    }
}

/** Displays a settings error using the error color role. */
@Composable
private fun ErrorText(text: String) {
    WeiSomeText(text, style = WeiSomeTypography.bodyMedium, color = WeiSomeColors.error)
}
