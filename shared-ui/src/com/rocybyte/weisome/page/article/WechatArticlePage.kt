package com.rocybyte.weisome.page.article

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.generated.resources.markdown_hint
import com.rocybyte.weisome.page.article.biz.WechatArticleViewModel
import com.rocybyte.weisome.page.article.screen.WechatArticleEditorScreen
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.jetbrains.compose.resources.stringResource

/** Navigation 3 destination for the WeChat article editor. */
@Composable
internal fun WechatArticlePage(
    articleId: String,
    onBack: () -> Unit,
) {
    val hint = stringResource(Res.string.markdown_hint)
    val viewModel = koinViewModel<WechatArticleViewModel> { parametersOf(hint, articleId) }
    val state by viewModel.uiState.collectAsState()
    val layoutState by viewModel.layoutState.collectAsState()
    val scope = rememberCoroutineScope()
    var leaving by remember { mutableStateOf(false) }

    WechatArticleEditorScreen(
        state = state,
        layoutState = layoutState,
        onMarkdownChanged = viewModel::onMarkdownChanged,
        onTitleChanged = viewModel::onTitleChanged,
        onCopyAsHtml = viewModel::copyAsHtml,
        onDismissCopyStatus = viewModel::dismissCopyStatus,
        onLayoutModeSelected = viewModel::onLayoutModeSelected,
        onCodeThemeSelected = viewModel::onCodeThemeSelected,
        onMarkdownThemeSelected = viewModel::onMarkdownThemeSelected,
        onBack = {
            if (!leaving) {
                leaving = true
                scope.launch {
                    viewModel.flushDraft()
                    onBack()
                }
            }
        },
    )
}
