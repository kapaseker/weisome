package com.rocybyte.weisome.page.article.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rocybyte.weisome.article.MarkdownThemeId
import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.generated.resources.ic_palette
import com.rocybyte.weisome.generated.resources.markdown_theme_ayu
import com.rocybyte.weisome.generated.resources.markdown_theme_chocolate
import com.rocybyte.weisome.generated.resources.markdown_theme_claudette
import com.rocybyte.weisome.generated.resources.markdown_theme_cyan
import com.rocybyte.weisome.generated.resources.markdown_theme_cyanosis
import com.rocybyte.weisome.generated.resources.markdown_theme_github
import com.rocybyte.weisome.generated.resources.markdown_theme_hydrogen
import com.rocybyte.weisome.generated.resources.markdown_theme_rim
import com.rocybyte.weisome.generated.resources.markdown_theme_selector
import com.rocybyte.weisome.generated.resources.markdown_theme_smart_blue
import com.rocybyte.weisome.generated.resources.markdown_theme_typora_paper
import com.rocybyte.weisome.generated.resources.markdown_theme_v_green
import com.rocybyte.weisome.generated.resources.markdown_theme_yu
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val MarkdownThemeEntries = listOf(
    MarkdownThemeId.GITHUB,
    MarkdownThemeId.HYDROGEN,
    MarkdownThemeId.SMART_BLUE,
    MarkdownThemeId.TYPORA_PAPER,
    MarkdownThemeId.RIM,
    MarkdownThemeId.CHOCOLATE,
    MarkdownThemeId.YU,
    MarkdownThemeId.CYANOSIS,
    MarkdownThemeId.CYAN,
    MarkdownThemeId.V_GREEN,
    MarkdownThemeId.CLAUDETTE,
    MarkdownThemeId.AYU,
)

/** Returns the localized display name for a Markdown theme id. */
@Composable
private fun MarkdownThemeId.displayName(): String = when (this) {
    MarkdownThemeId.GITHUB -> stringResource(Res.string.markdown_theme_github)
    MarkdownThemeId.HYDROGEN -> stringResource(Res.string.markdown_theme_hydrogen)
    MarkdownThemeId.SMART_BLUE -> stringResource(Res.string.markdown_theme_smart_blue)
    MarkdownThemeId.TYPORA_PAPER -> stringResource(Res.string.markdown_theme_typora_paper)
    MarkdownThemeId.RIM -> stringResource(Res.string.markdown_theme_rim)
    MarkdownThemeId.CHOCOLATE -> stringResource(Res.string.markdown_theme_chocolate)
    MarkdownThemeId.YU -> stringResource(Res.string.markdown_theme_yu)
    MarkdownThemeId.CYANOSIS -> stringResource(Res.string.markdown_theme_cyanosis)
    MarkdownThemeId.CYAN -> stringResource(Res.string.markdown_theme_cyan)
    MarkdownThemeId.V_GREEN -> stringResource(Res.string.markdown_theme_v_green)
    MarkdownThemeId.CLAUDETTE -> stringResource(Res.string.markdown_theme_claudette)
    MarkdownThemeId.AYU -> stringResource(Res.string.markdown_theme_ayu)
}

/** Renders the markdown theme choices through the common theme menu. */
@Composable
internal fun MarkdownThemeMenuButton(
    selectedTheme: MarkdownThemeId,
    onThemeSelected: (MarkdownThemeId) -> Unit,
    modifier: Modifier = Modifier,
) {
    ThemeMenuButton(
        entries = MarkdownThemeEntries,
        selectedTheme = selectedTheme,
        label = { it.displayName() },
        icon = painterResource(Res.drawable.ic_palette),
        contentDescription = stringResource(Res.string.markdown_theme_selector),
        onThemeSelected = onThemeSelected,
        modifier = modifier,
    )
}
