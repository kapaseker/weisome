package com.rocybyte.weisome.page.article.widget

import androidx.compose.ui.unit.dp
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownInline

/** Vertical margins of one block in dp and whether an empty block collapses through. */
internal data class BlockMargins(
    val top: Float,
    val bottom: Float,
    val collapsesThrough: Boolean = false,
)

/** Placement data for one block in a collapsed vertical flow. */
internal data class FlowItem(
    val collapsesThrough: Boolean,
    val gapBefore: Float,
)

/**
 * Result of collapsing the vertical margins of a sibling sequence.
 *
 * @property items one entry per input block, carrying the collapsed gap before each visible block.
 * @property leadingMargin collapsed margin before the first visible block, or the single collapsed
 * margin of an all-through sequence when [hasVisibleContent] is false.
 * @property trailingMargin collapsed margin after the last visible block, or the single collapsed
 * margin of an all-through sequence when [hasVisibleContent] is false.
 * @property hasVisibleContent whether at least one block has visible content.
 */
internal data class VerticalFlow(
    val items: List<FlowItem>,
    val leadingMargin: Float,
    val trailingMargin: Float,
    val hasVisibleContent: Boolean,
)

/**
 * Collapses signed vertical margins using CSS rules: all non-negative margins resolve to the
 * largest positive value, all negative margins resolve to the most negative value, and mixed
 * signs resolve to the largest positive plus the most negative value.
 */
internal fun collapseMargins(margins: List<Float>): Float {
    var largestPositive = 0f
    var mostNegative = 0f
    margins.forEach { margin ->
        if (margin >= 0f) {
            largestPositive = maxOf(largestPositive, margin)
        } else {
            mostNegative = minOf(mostNegative, margin)
        }
    }
    return largestPositive + mostNegative
}

/**
 * Collapses a vertical sequence of sibling blocks, folding empty through-blocks into the
 * surrounding gaps while preserving the original block indexes in [VerticalFlow.items].
 */
internal fun collapseBlockMargins(blocks: List<BlockMargins>): VerticalFlow {
    val items = ArrayList<FlowItem>(blocks.size)
    val pending = ArrayList<Float>()
    var leading = 0f
    var trailing = 0f
    var hasVisible = false

    blocks.forEach { block ->
        if (block.collapsesThrough) {
            pending += block.top
            pending += block.bottom
            items += FlowItem(collapsesThrough = true, gapBefore = 0f)
        } else {
            if (!hasVisible) {
                leading = collapseMargins(pending + block.top)
                items += FlowItem(collapsesThrough = false, gapBefore = 0f)
                hasVisible = true
            } else {
                items += FlowItem(
                    collapsesThrough = false,
                    gapBefore = collapseMargins(pending + block.top),
                )
            }
            pending.clear()
            pending += block.bottom
        }
    }

    if (hasVisible) {
        trailing = collapseMargins(pending)
        return VerticalFlow(
            items = items,
            leadingMargin = leading,
            trailingMargin = trailing,
            hasVisibleContent = true,
        )
    }

    val allCollapsed = collapseMargins(pending)
    return VerticalFlow(
        items = items,
        leadingMargin = allCollapsed,
        trailingMargin = allCollapsed,
        hasVisibleContent = false,
    )
}

/**
 * Returns the outer vertical margins for [block] under [styles].
 *
 * @param inQuote selects blockquote paragraph margins and nested blockquote margins.
 * @param atDocumentStart drops the top margin of a heading that opens the document.
 */
internal fun verticalMarginsFor(
    block: MarkdownBlock,
    styles: MarkdownPreviewStyles,
    inQuote: Boolean = false,
    atDocumentStart: Boolean = false,
): BlockMargins = when (block) {
    is MarkdownBlock.Heading -> headingMargins(block, styles, atDocumentStart)
    is MarkdownBlock.Paragraph -> paragraphMargins(block, styles, inQuote)
    is MarkdownBlock.ListBlock -> listMargins(block, styles)
    is MarkdownBlock.CodeBlock -> codeBlockMargins(block, styles)
    is MarkdownBlock.BlockQuote -> quoteMargins(block, styles, inQuote)
    MarkdownBlock.HorizontalRule -> horizontalRuleMargins(styles)
    is MarkdownBlock.Table -> tableMargins(block, styles)
}

/** Computes heading margins, preserving the document-start rule that removes an opening heading's top margin. */
private fun headingMargins(
    block: MarkdownBlock.Heading,
    styles: MarkdownPreviewStyles,
    atDocumentStart: Boolean,
): BlockMargins {
    val spec = styles.headingSpec(block.level)
    val top = if (atDocumentStart) 0f else spec.top.toFloat()
    val empty = isEmptyInlineContent(block.content) && !headingHasDecoration(block.level, spec, styles)
    return BlockMargins(top = top, bottom = spec.bottom.toFloat(), collapsesThrough = empty)
}

/** Returns whether a heading renders a border or decoration that prevents an empty heading from collapsing through. */
private fun headingHasDecoration(level: Int, spec: HeadingSpec, styles: MarkdownPreviewStyles): Boolean =
    spec.borderLeft ||
        spec.borderBottom ||
        spec.prefixEmoji.isNotEmpty() ||
        spec.prefixDot ||
        (level == 1 && (styles.h1HasPrefix || styles.h1AccentBar || styles.h1Watermark != null || styles.h1Icon != null)) ||
        (level == 2 && (styles.h2Icon != null || styles.h2AccentDots))

/** Computes paragraph margins, using the quote-specific pair inside blockquotes. */
private fun paragraphMargins(
    block: MarkdownBlock.Paragraph,
    styles: MarkdownPreviewStyles,
    inQuote: Boolean,
): BlockMargins {
    val top = if (inQuote) styles.quoteParagraphTopMargin else styles.paragraphTopMargin
    val bottom = if (inQuote) styles.quoteParagraphBottomMargin else styles.paragraphBottomMargin
    return BlockMargins(
        top = top.toFloat(),
        bottom = bottom.toFloat(),
        collapsesThrough = isEmptyInlineLines(block.lines),
    )
}

/** Computes list outer margins; an itemless list collapses through like other empty blocks. */
private fun listMargins(block: MarkdownBlock.ListBlock, styles: MarkdownPreviewStyles): BlockMargins =
    BlockMargins(
        top = styles.listTopMargin.toFloat(),
        bottom = styles.listBottomMargin.toFloat(),
        collapsesThrough = block.items.isEmpty(),
    )

/** Computes code-block margins; an empty block collapses through only without window chrome, border, or padding. */
private fun codeBlockMargins(block: MarkdownBlock.CodeBlock, styles: MarkdownPreviewStyles): BlockMargins {
    val empty = block.code.isEmpty() &&
        styles.codeBlockPaddingVertical == 0 &&
        styles.codeBlockBorderWidth <= 0.dp &&
        !styles.codeBlockHasWindowHeader &&
        !(styles.codeBlockHasLangLabel && block.language != null)
    return BlockMargins(
        top = styles.codeBlockTopMargin.toFloat(),
        bottom = styles.codeBlockBottomMargin.toFloat(),
        collapsesThrough = empty,
    )
}

/** Computes horizontal-rule margins; a rule always paints its line and never collapses through. */
private fun horizontalRuleMargins(styles: MarkdownPreviewStyles): BlockMargins {
    val margin = styles.ruleVerticalMargin.toFloat()
    return BlockMargins(top = margin, bottom = margin)
}

/** Computes table margins; a bordered or populated table is atomic and never collapses through. */
private fun tableMargins(block: MarkdownBlock.Table, styles: MarkdownPreviewStyles): BlockMargins =
    BlockMargins(
        top = styles.tableTopMargin.value,
        bottom = styles.tableBottomMargin.value,
        collapsesThrough = block.header.isEmpty() &&
            block.rows.isEmpty() &&
            styles.tableBorderWidth <= 0.dp,
    )

/**
 * Computes blockquote margins. Without a top border or top padding the first child's top margin
 * collapses with the quote's own top margin; the bottom edge follows the same rule. An empty
 * quote with no blocking edge and no visible decoration collapses through as a single margin.
 */
private fun quoteMargins(
    block: MarkdownBlock.BlockQuote,
    styles: MarkdownPreviewStyles,
    inQuote: Boolean,
): BlockMargins {
    val ownTop = if (inQuote) styles.quoteNestedVerticalMargin else styles.quoteVerticalMargin
    val ownBottom = if (inQuote) {
        styles.quoteNestedBottomMargin ?: styles.quoteNestedVerticalMargin
    } else {
        styles.quoteVerticalMargin
    }
    val topCollapses = quoteTopCollapses(styles)
    val bottomCollapses = quoteBottomCollapses(styles)
    val children = block.blocks.map { child ->
        verticalMarginsFor(child, styles, inQuote = true, atDocumentStart = false)
    }
    val flow = collapseBlockMargins(children)
    val effectiveTop = if (topCollapses) {
        collapseMargins(listOf(ownTop.toFloat(), flow.leadingMargin))
    } else {
        ownTop.toFloat()
    }
    val effectiveBottom = if (bottomCollapses) {
        collapseMargins(listOf(ownBottom.toFloat(), flow.trailingMargin))
    } else {
        ownBottom.toFloat()
    }
    val collapsesThrough = !flow.hasVisibleContent &&
        topCollapses &&
        bottomCollapses &&
        styles.quoteMinHeight <= 0.dp &&
        !styles.quoteHasMarks
    return BlockMargins(
        top = effectiveTop,
        bottom = effectiveBottom,
        collapsesThrough = collapsesThrough,
    )
}

/** Returns whether a blockquote's top edge allows its first child's top margin to collapse through. */
internal fun quoteTopCollapses(styles: MarkdownPreviewStyles): Boolean =
    !(styles.quoteHasBoxBorder && styles.quoteBorderWidth > 0.dp) &&
        styles.quotePaddingTop == 0 &&
        !(styles.quoteHasMarks && styles.quoteMarkImage != null)

/** Returns whether a blockquote's bottom edge allows its last child's bottom margin to collapse through. */
internal fun quoteBottomCollapses(styles: MarkdownPreviewStyles): Boolean =
    !(styles.quoteHasBoxBorder && styles.quoteBorderWidth > 0.dp) &&
        styles.quotePaddingBottom == 0

/** Returns whether a single inline contributes no painted content when empty. */
private fun MarkdownInline.hasEmptyContent(): Boolean = when (this) {
    is MarkdownInline.Text -> value.isEmpty()
    is MarkdownInline.Bold -> value.isEmpty()
    is MarkdownInline.Italic -> value.isEmpty()
    is MarkdownInline.Strikethrough -> value.isEmpty()
    is MarkdownInline.Link,
    is MarkdownInline.Code,
    is MarkdownInline.Image,
    -> false
}

/** Returns whether every line of inline content is empty. */
private fun isEmptyInlineContent(inlines: List<MarkdownInline>): Boolean =
    inlines.all { it.hasEmptyContent() }

/** Returns whether every line in a paragraph is empty. */
private fun isEmptyInlineLines(lines: List<List<MarkdownInline>>): Boolean =
    lines.all(::isEmptyInlineContent)
