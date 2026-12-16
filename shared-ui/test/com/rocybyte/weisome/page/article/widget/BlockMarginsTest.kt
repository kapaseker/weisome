package com.rocybyte.weisome.page.article.widget

import androidx.compose.ui.unit.dp
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownInline
import com.rocybyte.weisome.article.MarkdownThemeId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BlockMarginsTest {
    @Test
    /** Verifies non-negative margins collapse to the largest positive margin. */
    fun `collapses positive margins to the largest value`() {
        assertEquals(0f, collapseMargins(listOf(0f, 0f)))
        assertEquals(20f, collapseMargins(listOf(16f, 20f, 10f)))
    }

    @Test
    /** Verifies all-negative margins collapse to the most negative value rather than summing. */
    fun `collapses negative margins to the most negative value`() {
        assertEquals(-25f, collapseMargins(listOf(-10f, -25f, -5f)))
    }

    @Test
    /** Verifies mixed-sign margins resolve to the largest positive plus the most negative value. */
    fun `collapses mixed signs by summing positive and negative extremes`() {
        assertEquals(15f, collapseMargins(listOf(20f, -5f)))
        assertEquals(10f, collapseMargins(listOf(-10f, 20f)))
        assertEquals(-3f, collapseMargins(listOf(10f, -13f, 2f, -5f)))
    }

    @Test
    /** Verifies adjacent visible blocks collapse the previous bottom with the next top. */
    fun `collapses adjacent visible sibling margins`() {
        val flow = collapseBlockMargins(
            listOf(
                BlockMargins(top = 10f, bottom = 16f),
                BlockMargins(top = 20f, bottom = 5f),
            ),
        )

        assertTrue(flow.hasVisibleContent)
        assertEquals(10f, flow.leadingMargin)
        assertEquals(5f, flow.trailingMargin)
        assertFalse(flow.items[0].collapsesThrough)
        assertEquals(0f, flow.items[0].gapBefore)
        assertEquals(20f, flow.items[1].gapBefore)
    }

    @Test
    /** Verifies an empty through-block folds all of its margins into the collapsed gap between neighbours. */
    fun `folds an empty block into the next sibling gap`() {
        val flow = collapseBlockMargins(
            listOf(
                BlockMargins(top = 0f, bottom = 16f),
                BlockMargins(top = 30f, bottom = 40f, collapsesThrough = true),
                BlockMargins(top = 5f, bottom = 0f),
            ),
        )

        assertTrue(flow.hasVisibleContent)
        assertTrue(flow.items[1].collapsesThrough)
        assertEquals(40f, flow.items[2].gapBefore)
        assertEquals(0f, flow.leadingMargin)
        assertEquals(0f, flow.trailingMargin)
    }

    @Test
    /** Verifies leading and trailing empty blocks expose their collapsed margins outside the visible content. */
    fun `collapses through blocks at the sequence edges`() {
        val leading = collapseBlockMargins(
            listOf(
                BlockMargins(top = 20f, bottom = 30f, collapsesThrough = true),
                BlockMargins(top = 5f, bottom = 7f),
            ),
        )
        assertEquals(30f, leading.leadingMargin)
        assertEquals(7f, leading.trailingMargin)

        val trailing = collapseBlockMargins(
            listOf(
                BlockMargins(top = 5f, bottom = 16f),
                BlockMargins(top = 20f, bottom = 30f, collapsesThrough = true),
            ),
        )
        assertEquals(5f, trailing.leadingMargin)
        assertEquals(30f, trailing.trailingMargin)
    }

    @Test
    /** Verifies a sequence containing only through-blocks exposes one collapsed margin. */
    fun `collapses an all-through sequence into one margin`() {
        val flow = collapseBlockMargins(
            listOf(
                BlockMargins(top = 10f, bottom = -5f, collapsesThrough = true),
                BlockMargins(top = 20f, bottom = -10f, collapsesThrough = true),
            ),
        )

        assertFalse(flow.hasVisibleContent)
        assertEquals(10f, flow.leadingMargin)
        assertEquals(10f, flow.trailingMargin)
        assertTrue(flow.items.all { it.collapsesThrough })
    }

    @Test
    /** Verifies an empty input sequence has zero margins and no visible content. */
    fun `returns empty flow for no blocks`() {
        val flow = collapseBlockMargins(emptyList())

        assertFalse(flow.hasVisibleContent)
        assertEquals(0f, flow.leadingMargin)
        assertEquals(0f, flow.trailingMargin)
        assertTrue(flow.items.isEmpty())
    }

    @Test
    /** Verifies Chocolate paragraph and quote margins collapse to 20 above and below. */
    fun `collapses chocolate paragraph and quote margins`() {
        val styles = previewStylesFor(MarkdownThemeId.CHOCOLATE)
        val flow = collapseBlockMargins(
            listOf(
                verticalMarginsFor(paragraph("Before"), styles),
                verticalMarginsFor(quote(paragraph("Quoted")), styles),
                verticalMarginsFor(paragraph("After"), styles),
            ),
        )

        assertEquals(0f, flow.leadingMargin)
        assertEquals(20f, flow.items[1].gapBefore)
        assertEquals(20f, flow.items[2].gapBefore)
        assertEquals(16f, flow.trailingMargin)
    }

    @Test
    /** Verifies Rim quote margins collapse with the first and last child because padding is zero and border is left-only. */
    fun `collapses rim quote child margins through quote edges`() {
        val styles = previewStylesFor(MarkdownThemeId.RIM)
        val margins = verticalMarginsFor(quote(paragraph("Quoted")), styles)

        assertTrue(quoteTopCollapses(styles))
        assertTrue(quoteBottomCollapses(styles))
        assertEquals(BlockMargins(top = 14f, bottom = 14f), margins)
    }

    @Test
    /** Verifies Hydrogen quote padding prevents parent-child margin collapse at both edges. */
    fun `keeps hydrogen quote margins inside padding`() {
        val styles = previewStylesFor(MarkdownThemeId.HYDROGEN)
        val margins = verticalMarginsFor(quote(paragraph("Quoted")), styles)

        assertFalse(quoteTopCollapses(styles))
        assertFalse(quoteBottomCollapses(styles))
        assertEquals(BlockMargins(top = 22f, bottom = 22f), margins)
    }

    @Test
    /** Verifies a box border blocks parent-child collapse while a zero-width box border does not. */
    fun `blocks quote child collapse with box border`() {
        val blockBase = previewStylesFor(MarkdownThemeId.GITHUB).copy(
            quotePaddingTop = 0,
            quotePaddingBottom = 0,
            quoteVerticalMargin = 20,
            quoteParagraphTopMargin = 10,
            quoteParagraphBottomMargin = 10,
            quoteHasBoxBorder = true,
            quoteBorderWidth = 1.dp,
        )
        val bordered = verticalMarginsFor(quote(paragraph("Quoted")), blockBase)
        assertEquals(BlockMargins(top = 20f, bottom = 20f), bordered)
        assertFalse(quoteTopCollapses(blockBase))
        assertFalse(quoteBottomCollapses(blockBase))

        val zeroWidthBorder = blockBase.copy(quoteBorderWidth = 0.dp)
        assertEquals(BlockMargins(top = 20f, bottom = 20f), verticalMarginsFor(quote(paragraph("Quoted")), zeroWidthBorder))
        assertTrue(quoteTopCollapses(zeroWidthBorder))
        assertTrue(quoteBottomCollapses(zeroWidthBorder))
    }

    @Test
    /** Verifies nested quote margins collapse through both quote levels into a single outer margin. */
    fun `collapses nested quote margins through both levels`() {
        val styles = previewStylesFor(MarkdownThemeId.GITHUB).copy(
            quotePaddingTop = 0,
            quotePaddingBottom = 0,
            quoteVerticalMargin = 20,
            quoteNestedVerticalMargin = 30,
            quoteParagraphTopMargin = 6,
            quoteParagraphBottomMargin = 6,
        )
        val inner = quote(paragraph("Inner"))
        val outer = quote(inner)

        assertEquals(BlockMargins(top = 30f, bottom = 30f), verticalMarginsFor(inner, styles, inQuote = true))
        assertEquals(BlockMargins(top = 30f, bottom = 30f), verticalMarginsFor(outer, styles))
    }

    @Test
    /** Verifies an opening heading drops its top margin while non-opening headings keep it. */
    fun `drops opening heading top margin only at document start`() {
        val styles = previewStylesFor(MarkdownThemeId.RIM)
        val heading = MarkdownBlock.Heading(1, listOf(MarkdownInline.Text("Title")))

        assertEquals(BlockMargins(top = 0f, bottom = 18f), verticalMarginsFor(heading, styles, atDocumentStart = true))
        assertEquals(BlockMargins(top = 18f, bottom = 18f), verticalMarginsFor(heading, styles))
    }

    @Test
    /** Verifies empty paragraphs and plain headings collapse through, including empty inline lines. */
    fun `declares empty paragraph and plain heading as collapsing through`() {
        val rim = previewStylesFor(MarkdownThemeId.RIM)
        assertTrue(verticalMarginsFor(MarkdownBlock.Paragraph(emptyList()), rim).collapsesThrough)
        assertTrue(verticalMarginsFor(MarkdownBlock.Paragraph(listOf(emptyList())), rim).collapsesThrough)
        assertTrue(
            verticalMarginsFor(
                MarkdownBlock.Heading(1, emptyList()),
                rim,
            ).collapsesThrough,
        )
        assertFalse(verticalMarginsFor(paragraph("Text"), rim).collapsesThrough)
    }

    @Test
    /** Verifies heading borders and decorations prevent an empty heading from collapsing through. */
    fun `keeps decorated empty headings visible`() {
        val hydrogen = previewStylesFor(MarkdownThemeId.HYDROGEN)
        val chocolate = previewStylesFor(MarkdownThemeId.CHOCOLATE)
        val github = previewStylesFor(MarkdownThemeId.GITHUB)

        assertFalse(verticalMarginsFor(MarkdownBlock.Heading(2, emptyList()), hydrogen).collapsesThrough)
        assertFalse(verticalMarginsFor(MarkdownBlock.Heading(1, emptyList()), chocolate).collapsesThrough)
        assertFalse(verticalMarginsFor(MarkdownBlock.Heading(1, emptyList()), github).collapsesThrough)
    }

    @Test
    /** Verifies code blocks only collapse through when empty and free of padding, border, and chrome. */
    fun `requires empty code block without box edges to collapse through`() {
        val github = previewStylesFor(MarkdownThemeId.GITHUB)
        val empty = MarkdownBlock.CodeBlock(language = null, code = "")
        assertFalse(verticalMarginsFor(empty, github).collapsesThrough)

        val bare = github.copy(codeBlockPaddingVertical = 0, codeBlockBorderWidth = 0.dp)
        assertTrue(verticalMarginsFor(empty, bare).collapsesThrough)
        assertFalse(verticalMarginsFor(empty.copy(code = "x"), bare).collapsesThrough)

        val labelled = bare.copy(codeBlockHasLangLabel = true)
        assertFalse(
            verticalMarginsFor(
                empty.copy(language = com.rocybyte.weisome.article.CodeLanguage.Kotlin),
                labelled,
            ).collapsesThrough,
        )
    }

    @Test
    /** Verifies empty lists and borderless empty tables collapse through, while rules never do. */
    fun `declares atomic block emptiness explicitly`() {
        val github = previewStylesFor(MarkdownThemeId.GITHUB)
        assertTrue(
            verticalMarginsFor(
                MarkdownBlock.ListBlock(ordered = false, items = emptyList()),
                github,
            ).collapsesThrough,
        )
        assertFalse(
            verticalMarginsFor(
                MarkdownBlock.ListBlock(
                    ordered = false,
                    items = listOf(com.rocybyte.weisome.article.ListItem(listOf(MarkdownInline.Text("Item")))),
                ),
                github,
            ).collapsesThrough,
        )
        val emptyTable = MarkdownBlock.Table(header = emptyList(), rows = emptyList())
        assertFalse(verticalMarginsFor(emptyTable, github).collapsesThrough)
        assertTrue(verticalMarginsFor(emptyTable, github.copy(tableBorderWidth = 0.dp)).collapsesThrough)
        assertFalse(verticalMarginsFor(MarkdownBlock.HorizontalRule, github).collapsesThrough)
    }

    @Test
    /** Verifies an empty padding-free quote collapses through, including through its empty children. */
    fun `collapses empty quotes through when unconcealed`() {
        val github = previewStylesFor(MarkdownThemeId.GITHUB).copy(
            quotePaddingTop = 0,
            quotePaddingBottom = 0,
            quoteVerticalMargin = 20,
            quoteHasMarks = false,
            quoteMinHeight = 0.dp,
        )
        val emptyQuote = MarkdownBlock.BlockQuote(emptyList())
        assertEquals(BlockMargins(top = 20f, bottom = 20f, collapsesThrough = true), verticalMarginsFor(emptyQuote, github))

        val childMargins = github.copy(
            quoteParagraphTopMargin = 30,
            quoteParagraphBottomMargin = 40,
        )
        val withEmptyParagraph = MarkdownBlock.BlockQuote(
            listOf(MarkdownBlock.Paragraph(emptyList())),
        )
        assertEquals(
            BlockMargins(top = 40f, bottom = 40f, collapsesThrough = true),
            verticalMarginsFor(withEmptyParagraph, childMargins),
        )

        val withMinHeight = github.copy(quoteMinHeight = 37.dp)
        assertFalse(verticalMarginsFor(emptyQuote, withMinHeight).collapsesThrough)
    }

    @Test
    /** Verifies table margins map from Dp while list, code, and rule margins map from integer values. */
    fun `maps non paragraph block margins from theme styles`() {
        val smartBlue = previewStylesFor(MarkdownThemeId.SMART_BLUE)
        val table = MarkdownBlock.Table(
            header = listOf(listOf(MarkdownInline.Text("A"))),
            rows = emptyList(),
        )
        assertEquals(BlockMargins(top = 16f, bottom = 16f), verticalMarginsFor(table, smartBlue))

        val github = previewStylesFor(MarkdownThemeId.GITHUB)
        assertEquals(
            BlockMargins(top = 0f, bottom = 16f),
            verticalMarginsFor(
                MarkdownBlock.ListBlock(
                    ordered = false,
                    items = listOf(com.rocybyte.weisome.article.ListItem(listOf(MarkdownInline.Text("Item")))),
                ),
                github,
            ),
        )
        assertEquals(
            BlockMargins(top = 0f, bottom = 16f),
            verticalMarginsFor(MarkdownBlock.CodeBlock(null, "x"), github),
        )
        assertEquals(
            BlockMargins(top = 24f, bottom = 24f),
            verticalMarginsFor(MarkdownBlock.HorizontalRule, github),
        )
    }

    /** Builds a simple single-line paragraph block for margin tests. */
    private fun paragraph(text: String): MarkdownBlock.Paragraph =
        MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text(text))))

    /** Builds a blockquote containing one block for margin tests. */
    private fun quote(child: MarkdownBlock): MarkdownBlock.BlockQuote =
        MarkdownBlock.BlockQuote(listOf(child))
}
