package com.rocybyte.weisome.page.article.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.generated.resources.code_theme_atom_one
import com.rocybyte.weisome.generated.resources.code_theme_darcula
import com.rocybyte.weisome.generated.resources.code_theme_github_light
import com.rocybyte.weisome.generated.resources.code_theme_matrix
import com.rocybyte.weisome.generated.resources.code_theme_monokai
import com.rocybyte.weisome.generated.resources.code_theme_notepad
import com.rocybyte.weisome.generated.resources.code_theme_one_dark_pro
import com.rocybyte.weisome.generated.resources.code_theme_pastel
import com.rocybyte.weisome.generated.resources.code_theme_selector
import com.rocybyte.weisome.generated.resources.ic_code_pen
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val CodeThemeEntries = listOf(
    CodeThemeId.GITHUB_LIGHT,
    CodeThemeId.DARCULA,
    CodeThemeId.MONOKAI,
    CodeThemeId.NOTEPAD,
    CodeThemeId.MATRIX,
    CodeThemeId.PASTEL,
    CodeThemeId.ATOM_ONE,
    CodeThemeId.ONE_DARK_PRO,
)

/** Returns the localized display name for a code theme id. */
@Composable
private fun CodeThemeId.displayName(): String = when (this) {
    CodeThemeId.GITHUB_LIGHT -> stringResource(Res.string.code_theme_github_light)
    CodeThemeId.DARCULA -> stringResource(Res.string.code_theme_darcula)
    CodeThemeId.MONOKAI -> stringResource(Res.string.code_theme_monokai)
    CodeThemeId.NOTEPAD -> stringResource(Res.string.code_theme_notepad)
    CodeThemeId.MATRIX -> stringResource(Res.string.code_theme_matrix)
    CodeThemeId.PASTEL -> stringResource(Res.string.code_theme_pastel)
    CodeThemeId.ATOM_ONE -> stringResource(Res.string.code_theme_atom_one)
    CodeThemeId.ONE_DARK_PRO -> stringResource(Res.string.code_theme_one_dark_pro)
}

/** Renders the code theme choices through the common theme menu. */
@Composable
internal fun CodeThemeMenuButton(
    selectedTheme: CodeThemeId,
    onThemeSelected: (CodeThemeId) -> Unit,
    modifier: Modifier = Modifier,
) {
    ThemeMenuButton(
        entries = CodeThemeEntries,
        selectedTheme = selectedTheme,
        label = { it.displayName() },
        icon = painterResource(Res.drawable.ic_code_pen),
        contentDescription = stringResource(Res.string.code_theme_selector),
        onThemeSelected = onThemeSelected,
        modifier = modifier,
    )
}
