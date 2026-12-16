package com.rocybyte.weisome.page.article.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.CodeThemes
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownDocument
import com.rocybyte.weisome.article.MarkdownThemeId

/**
 * Renders a structured Markdown document using the theme's preview styles.
 *
 * @param markdownTheme style set applied to every block widget via LocalMarkdownPreviewStyles.
 * @param codeTheme code highlight theme applied to code blocks through LocalCodeTheme.
 * @param onBlockPositioned when non-null, invoked for every top-level block with its
 * index and top offset in the scroll content, used for split-view scroll synchronization.
 */
@Composable
internal fun WechatArticlePreview(
    document: MarkdownDocument,
    markdownTheme: MarkdownThemeId,
    codeTheme: CodeThemeId,
    modifier: Modifier = Modifier,
    onBlockPositioned: ((blockIndex: Int, topPx: Float) -> Unit)? = null,
) {
    CompositionLocalProvider(
        LocalMarkdownPreviewStyles provides previewStylesFor(markdownTheme),
        LocalCodeTheme provides CodeThemes.forId(codeTheme),
    ) {
        val articleModifier = when (markdownTheme) {
            MarkdownThemeId.CHOCOLATE -> modifier.articleGrid(Color(72, 42, 10).copy(alpha = 0.05f), 0.05f)
            MarkdownThemeId.SMART_BLUE -> modifier.articleGrid(Color(60, 10, 30).copy(alpha = 0.04f), 0.03f)
            else -> modifier
        }
        Column(articleModifier) {
            RenderBlocks(document.blocks, onBlockPositioned = onBlockPositioned)
        }
    }
}

/** Paints centered 20dp tiles behind the content using the theme's grid color and line fraction. */
private fun Modifier.articleGrid(color: Color, lineFraction: Float): Modifier = drawBehind {
    val step = 20.dp.toPx()
    val lineWidth = step * lineFraction
    // CSS centers a tile, then repeats it in both directions; 360deg puts the horizontal line at its bottom.
    var x = ((size.width - step) / 2f % step + step) % step - step
    while (x < size.width) {
        val left = x.coerceAtLeast(0f)
        val right = (x + lineWidth).coerceAtMost(size.width)
        if (right > left) drawRect(color, Offset(left, 0f), Size(right - left, size.height))
        x += step
    }
    var y = ((size.height - step) / 2f % step + step) % step - lineWidth
    while (y < size.height) {
        val top = y.coerceAtLeast(0f)
        val bottom = (y + lineWidth).coerceAtMost(size.height)
        if (bottom > top) drawRect(color, Offset(0f, top), Size(size.width, bottom - top))
        y += step
    }
}

/**
 * Dispatches each block type to its theme-styled preview widget and distributes collapsed
 * vertical margins between them.
 *
 * @param inQuote true when rendering inside a blockquote, selecting quote paragraph and nested
 * quote margins.
 * @param suppressLeadingMargin true when the parent blockquote has a collapsible top edge so the
 * first child's leading margin is already folded into the quote's outer margin.
 * @param suppressTrailingMargin true when the parent blockquote has a collapsible bottom edge so
 * the last child's trailing margin is already folded into the quote's outer margin.
 * @param onBlockPositioned when non-null, invoked for every top-level block with its top offset
 * in the scroll content; nested invocations never pass it, so only top-level blocks are measured.
 */
@Composable
internal fun RenderBlocks(
    blocks: List<MarkdownBlock>,
    inQuote: Boolean = false,
    suppressLeadingMargin: Boolean = false,
    suppressTrailingMargin: Boolean = false,
    onBlockPositioned: ((blockIndex: Int, topPx: Float) -> Unit)? = null,
) {
    val styles = LocalMarkdownPreviewStyles.current
    val density = LocalDensity.current
    val margins = blocks.mapIndexed { index, block ->
        verticalMarginsFor(block, styles, inQuote, atDocumentStart = index == 0 && !inQuote)
    }
    val flow = collapseBlockMargins(margins)
    val lastVisibleIndex = flow.items.indexOfLast { !it.collapsesThrough }
    var seenVisible = false

    blocks.forEachIndexed { index, block ->
        val item = flow.items[index]
        if (item.collapsesThrough) {
            if (onBlockPositioned != null) {
                Box(
                    Modifier.onGloballyPositioned { coordinates ->
                        reportBlockTop(coordinates, index, 0f, onBlockPositioned)
                    },
                )
            }
            return@forEachIndexed
        }
        // Claudette's prose-lead: the paragraph directly after a top-level h1 renders larger.
        val prev = blocks.getOrNull(index - 1)
        val isLead = !inQuote &&
            block is MarkdownBlock.Paragraph &&
            prev is MarkdownBlock.Heading &&
            prev.level == 1
        val topGap = if (!seenVisible) {
            if (suppressLeadingMargin) 0f else flow.leadingMargin
        } else {
            item.gapBefore
        }
        seenVisible = true
        val bottomGap = if (index == lastVisibleIndex && !suppressTrailingMargin) flow.trailingMargin else 0f
        val content: @Composable () -> Unit = {
            when (block) {
                is MarkdownBlock.Heading -> Heading(block)
                is MarkdownBlock.Paragraph -> Paragraph(block, inQuote, isLead)
                is MarkdownBlock.ListBlock -> ListBlock(block)
                is MarkdownBlock.CodeBlock -> CodeBlock(block)
                is MarkdownBlock.BlockQuote -> BlockQuote(block, nested = inQuote)
                is MarkdownBlock.HorizontalRule -> HorizontalRule()
                is MarkdownBlock.Table -> Table(block)
            }
        }
        val spacing = Modifier.verticalBlockSpacing(topGap, bottomGap)
        val blockModifier = if (onBlockPositioned != null) {
            val topGapPx = with(density) { topGap.dp.roundToPx().toFloat() }
            Modifier.onGloballyPositioned { coordinates ->
                // Report the block content top: the outer box reports the collapsed gap's start,
                // so add the leading gap offset while keeping the parent-relative difference
                // invariant under scrolling.
                reportBlockTop(coordinates, index, topGapPx, onBlockPositioned)
            }.then(spacing)
        } else {
            spacing
        }
        Box(blockModifier) {
            content()
        }
    }

    if (!flow.hasVisibleContent && !suppressLeadingMargin && !suppressTrailingMargin) {
        val gap = flow.leadingMargin
        if (gap > 0f) Spacer(Modifier.height(gap.dp))
    }
}

/** Reports a block's top offset relative to its wrapping scroll Column. */
private fun reportBlockTop(
    coordinates: androidx.compose.ui.layout.LayoutCoordinates,
    index: Int,
    offsetPx: Float,
    onBlockPositioned: (Int, Float) -> Unit,
) {
    val originY = coordinates.localToWindow(Offset.Zero).y
    val parentOriginY = coordinates.parentLayoutCoordinates?.localToWindow(Offset.Zero)?.y
    onBlockPositioned(index, originY - (parentOriginY ?: 0f) + offsetPx)
}

/**
 * Inserts signed vertical spacing before and after a block. Positive gaps separate siblings while
 * negative gaps place the block over the preceding content, mirroring CSS negative margins.
 */
private fun Modifier.verticalBlockSpacing(topGap: Float, bottomGap: Float): Modifier =
    if (topGap == 0f && bottomGap == 0f) {
        this
    } else {
        layout { measurable, constraints ->
            val top = topGap.dp.roundToPx()
            val bottom = bottomGap.dp.roundToPx()
            val placeable = measurable.measure(constraints)
            // ponytail: a negative margin larger than the block clamps the reported height at
            // zero; CSS lets that overflow paint outside normal flow.
            val height = (placeable.height + top + bottom).coerceAtLeast(0)
            layout(placeable.width, height) {
                placeable.place(0, top)
            }
        }
    }
