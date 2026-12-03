package com.rocybyte.weisome.page.article.screen

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import com.rocybyte.weisome.article.ArticleLayoutMode
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.MarkdownThemeId
import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.generated.resources.article_layout_editor_only
import com.rocybyte.weisome.generated.resources.article_layout_preview_only
import com.rocybyte.weisome.generated.resources.article_layout_split
import com.rocybyte.weisome.generated.resources.article_title_label
import com.rocybyte.weisome.generated.resources.article_title_placeholder
import com.rocybyte.weisome.generated.resources.back
import com.rocybyte.weisome.generated.resources.copy_button
import com.rocybyte.weisome.generated.resources.copy_failure
import com.rocybyte.weisome.generated.resources.copy_success
import com.rocybyte.weisome.generated.resources.ic_article_back
import com.rocybyte.weisome.generated.resources.ic_article_copy
import com.rocybyte.weisome.generated.resources.ic_article_preview
import com.rocybyte.weisome.generated.resources.ic_article_source
import com.rocybyte.weisome.generated.resources.ic_article_split
import com.rocybyte.weisome.generated.resources.markdown_hint
import com.rocybyte.weisome.page.article.biz.ArticleLayoutUiState
import com.rocybyte.weisome.page.article.biz.WechatArticleUiState
import com.rocybyte.weisome.page.article.widget.ArticleTitleDialog
import com.rocybyte.weisome.page.article.widget.CodeThemeMenuButton
import com.rocybyte.weisome.page.article.widget.MarkdownThemeMenuButton
import com.rocybyte.weisome.page.article.widget.WechatArticlePreview
import com.rocybyte.weisome.ui.WeiSomeBorders
import com.rocybyte.weisome.ui.WeiSomeColors
import com.rocybyte.weisome.ui.WeiSomeSpacing
import com.rocybyte.weisome.ui.WeiSomeTypography
import com.rocybyte.weisome.widget.LocalWeiSomeSnackbar
import com.rocybyte.weisome.widget.MediumIconButton
import com.rocybyte.weisome.widget.WeiSomePrimaryButton
import com.rocybyte.weisome.widget.WeiSomeText
import com.rocybyte.weisome.widget.WeiSomeTextField
import com.rocybyte.weisome.widget.weiSomeControlSurface
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Minimum editor height in text lines before the field starts scrolling. */
private const val EDITOR_MIN_LINES = 12

/** Renders the editor, preview, and copy controls for the article workflow. */
@Composable
internal fun WechatArticleEditorScreen(
    state: WechatArticleUiState,
    layoutState: ArticleLayoutUiState,
    onBack: () -> Unit,
    onMarkdownChanged: (String) -> Unit,
    onTitleChanged: (String) -> Unit,
    onCopyAsHtml: () -> Unit,
    onDismissCopyStatus: () -> Unit,
    onLayoutModeSelected: (ArticleLayoutMode) -> Unit,
    onCodeThemeSelected: (CodeThemeId) -> Unit,
    onMarkdownThemeSelected: (MarkdownThemeId) -> Unit,
) {
    var showRenameDialog by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(start = WeiSomeSpacing.gutter, end = WeiSomeSpacing.gutter, bottom = WeiSomeSpacing.gutter),
            verticalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackSmall),
        ) {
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
                val titleInteractionSource = remember { MutableInteractionSource() }
                val titleHovered by titleInteractionSource.collectIsHoveredAsState()
                WeiSomeText(
                    text = state.title,
                    style = WeiSomeTypography.h3,
                    color = if (titleHovered) WeiSomeColors.primary else WeiSomeColors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                        .weiSomeControlSurface(titleInteractionSource)
                        .clickable(
                            interactionSource = titleInteractionSource,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = { showRenameDialog = true },
                        )
                        .padding(WeiSomeSpacing.stackExtraSmall),
                )
                if (layoutState.isLoaded) {
                    ArticleLayoutSelector(
                        selectedMode = layoutState.mode,
                        onModeSelected = onLayoutModeSelected,
                    )
                }
                WeiSomePrimaryButton(
                    onClick = onCopyAsHtml,
                    icon = painterResource(Res.drawable.ic_article_copy),
                    text = stringResource(Res.string.copy_button),
                    enabled = state.markdown.isNotBlank(),
                )
            }
            Box(
                Modifier.fillMaxWidth()
                    .height(WeiSomeBorders.thin)
                    .background(WeiSomeColors.surfaceContainerHigh),
            )
            val hint = stringResource(Res.string.markdown_hint)
            if (layoutState.isLoaded && state.isArticleLoaded) {
                ArticleWorkspace(
                    state = state,
                    mode = layoutState.mode,
                    hint = hint,
                    onMarkdownChanged = onMarkdownChanged,
                    onCodeThemeSelected = onCodeThemeSelected,
                    onMarkdownThemeSelected = onMarkdownThemeSelected,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
        CopyStatusSnackbar(
            status = state.copySucceeded,
            onDismiss = onDismissCopyStatus,
        )
    }
    if (showRenameDialog) {
        ArticleTitleDialog(
            title = stringResource(Res.string.article_title_label),
            initialValue = state.title,
            placeholder = stringResource(Res.string.article_title_placeholder),
            onConfirm = { title ->
                onTitleChanged(title)
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false },
        )
    }
}

/**
 * Bridges the one-shot copy result into the global snackbar: shows the feedback once the
 * state emits a result, then clears the source state so the same result cannot re-show.
 */
@Composable
private fun CopyStatusSnackbar(
    status: Boolean?,
    onDismiss: () -> Unit,
) {
    val snackbar = LocalWeiSomeSnackbar.current
    val successMessage = stringResource(Res.string.copy_success)
    val failureMessage = stringResource(Res.string.copy_failure)

    LaunchedEffect(status) {
        if (status != null) {
            snackbar.show(
                message = if (status) successMessage else failureMessage,
                isError = !status,
            )
            onDismiss()
        }
    }
}

/** Renders the three mutually exclusive article layout choices. */
@Composable
private fun ArticleLayoutSelector(
    selectedMode: ArticleLayoutMode,
    onModeSelected: (ArticleLayoutMode) -> Unit,
) {
    Row(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackExtraSmall),
    ) {
        for (mode in ArticleLayoutMode.entries) {
            val (icon, label) = when (mode) {
                ArticleLayoutMode.EDITOR_ONLY -> Res.drawable.ic_article_source to Res.string.article_layout_editor_only
                ArticleLayoutMode.SPLIT -> Res.drawable.ic_article_split to Res.string.article_layout_split
                ArticleLayoutMode.PREVIEW_ONLY -> Res.drawable.ic_article_preview to Res.string.article_layout_preview_only
            }
            MediumIconButton(
                onClick = { onModeSelected(mode) },
                painter = painterResource(icon),
                contentDescription = stringResource(label),
                selected = mode == selectedMode,
            )
        }
    }
}

/** Displays the editor, preview, or equal split according to the selected layout mode. */
@Composable
private fun ArticleWorkspace(
    state: WechatArticleUiState,
    mode: ArticleLayoutMode,
    hint: String,
    onMarkdownChanged: (String) -> Unit,
    onCodeThemeSelected: (CodeThemeId) -> Unit,
    onMarkdownThemeSelected: (MarkdownThemeId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val editorScroll = rememberScrollState()
    val previewScroll = rememberScrollState()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackExtraSmall)) {
        if (mode != ArticleLayoutMode.EDITOR_ONLY) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarkdownThemeMenuButton(
                    selectedTheme = state.markdownTheme,
                    onThemeSelected = onMarkdownThemeSelected,
                )
                CodeThemeMenuButton(
                    selectedTheme = state.codeTheme,
                    onThemeSelected = onCodeThemeSelected,
                )
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f)) {
            when (mode) {
                ArticleLayoutMode.EDITOR_ONLY -> ArticleEditor(
                    state = state,
                    hint = hint,
                    onMarkdownChanged = onMarkdownChanged,
                    modifier = Modifier.fillMaxSize(),
                    scrollState = editorScroll,
                )

                ArticleLayoutMode.SPLIT -> {
                    val textLayout = remember { mutableStateOf<TextLayoutResult?>(null) }
                    // Re-created whenever the document changes so stale block positions never survive a re-parse.
                    val blockTops = remember(state.preview) { mutableStateMapOf<Int, Float>() }
                    SplitScrollSync(
                        editorScroll = editorScroll,
                        previewScroll = previewScroll,
                        textLayout = textLayout,
                        blockRanges = state.preview.blockRanges,
                        blockTops = blockTops,
                    )
                    ArticleEditor(
                        state = state,
                        hint = hint,
                        onMarkdownChanged = onMarkdownChanged,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        scrollState = editorScroll,
                        onTextLayout = { textLayout.value = it },
                    )
                    ArticlePreviewPane(
                        state = state,
                        scrollState = previewScroll,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onBlockPositioned = { index, top -> blockTops[index] = top },
                    )
                }

                ArticleLayoutMode.PREVIEW_ONLY -> ArticlePreviewPane(
                    state = state,
                    scrollState = previewScroll,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** Renders the Markdown source editor within the supplied layout bounds. */
@Composable
private fun ArticleEditor(
    state: WechatArticleUiState,
    hint: String,
    onMarkdownChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState? = null,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    WeiSomeTextField(
        value = state.markdown,
        onValueChange = onMarkdownChanged,
        modifier = modifier,
        placeholder = hint,
        minLines = EDITOR_MIN_LINES,
        scrollState = scrollState,
        onTextLayout = onTextLayout,
    )
}

/** Renders the scrolling preview at the full width offered by its current layout region. */
@Composable
private fun ArticlePreviewPane(
    state: WechatArticleUiState,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    onBlockPositioned: ((blockIndex: Int, topPx: Float) -> Unit)? = null,
) {
    Box(
        modifier.verticalScroll(scrollState)
            .padding(start = WeiSomeSpacing.stackSmall)
            .alpha(if (state.markdown.isBlank()) 0.42f else 1f),
    ) {
        WechatArticlePreview(
            document = state.preview,
            markdownTheme = state.markdownTheme,
            codeTheme = state.codeTheme,
            modifier = Modifier.fillMaxWidth(),
            onBlockPositioned = onBlockPositioned,
        )
    }
}
