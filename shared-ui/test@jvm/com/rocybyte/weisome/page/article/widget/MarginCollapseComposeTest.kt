@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.rocybyte.weisome.page.article.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocybyte.weisome.article.CodeTheme
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.CodeThemes
import com.rocybyte.weisome.article.ListItem
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownInline
import com.rocybyte.weisome.article.MarkdownThemeId
import org.jetbrains.skia.Bitmap
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SCENE_WIDTH = 240
private const val SCENE_HEIGHT = 800
private const val WHITE = 0xFFFFFFFF.toInt()
private const val RED = 0xFFE00000.toInt()
private const val BLUE = 0xFF0000FF.toInt()
private const val GREEN = 0xFF00AA00.toInt()
private const val NESTED_RED = 0xFFE00000.toInt()
private val DEFAULT_CODE_THEME = CodeThemes.forId(CodeThemeId.GITHUB_LIGHT)

/** Rendered block top positions and the wrapping preview column's total height. */
private data class RenderedDocument(
    val tops: Map<Int, Float>,
    val rootHeight: Float,
)

/**
 * Renders [blocks] through [RenderBlocks] in a fixed-size white Compose scene, recording block
 * content tops and the preview column's height.
 */
private fun renderDocument(
    blocks: List<MarkdownBlock>,
    styles: MarkdownPreviewStyles,
    codeTheme: CodeTheme = DEFAULT_CODE_THEME,
): RenderedDocument {
    val tops = mutableMapOf<Int, Float>()
    var rootHeight = 0f
    val scene = ImageComposeScene(SCENE_WIDTH, SCENE_HEIGHT) {
        TestDocument(
            blocks = blocks,
            styles = styles,
            codeTheme = codeTheme,
            onRootHeight = { rootHeight = it },
            onBlockPositioned = { index, top -> tops[index] = top },
        )
    }
    try {
        scene.render().use { }
    } finally {
        scene.close()
    }
    return RenderedDocument(tops, rootHeight)
}

/** Renders [blocks] and returns the pixel color at column [x] for every row. */
private fun columnColors(
    blocks: List<MarkdownBlock>,
    styles: MarkdownPreviewStyles,
    x: Int = SCENE_WIDTH / 2,
    codeTheme: CodeTheme = DEFAULT_CODE_THEME,
): List<Int> {
    val scene = ImageComposeScene(SCENE_WIDTH, SCENE_HEIGHT) {
        TestDocument(
            blocks = blocks,
            styles = styles,
            codeTheme = codeTheme,
            onRootHeight = {},
            onBlockPositioned = null,
        )
    }
    try {
        return scene.render().use { image ->
            Bitmap.makeFromImage(image).use { bitmap ->
                List(SCENE_HEIGHT) { y -> bitmap.getColor(x, y) }
            }
        }
    } finally {
        scene.close()
    }
}

/** Measures the intrinsic widget height of one block under [styles] at the preview width. */
private fun measureBlockHeight(
    styles: MarkdownPreviewStyles,
    codeTheme: CodeTheme = DEFAULT_CODE_THEME,
    content: @Composable () -> Unit,
): Float {
    var height = 0f
    val scene = ImageComposeScene(SCENE_WIDTH, SCENE_HEIGHT) {
        Box(Modifier.fillMaxSize().background(Color.White)) {
            CompositionLocalProvider(
                LocalMarkdownPreviewStyles provides styles,
                LocalCodeTheme provides codeTheme,
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier.fillMaxWidth().onGloballyPositioned { height = it.size.height.toFloat() },
                    ) {
                        content()
                    }
                }
            }
        }
    }
    try {
        scene.render().use { }
    } finally {
        scene.close()
    }
    return height
}

/** Hosts [RenderBlocks] inside the white preview column used by Compose margin tests. */
@Composable
private fun TestDocument(
    blocks: List<MarkdownBlock>,
    styles: MarkdownPreviewStyles,
    codeTheme: CodeTheme,
    onRootHeight: (Float) -> Unit,
    onBlockPositioned: ((Int, Float) -> Unit)?,
) {
    Box(Modifier.fillMaxSize().background(Color.White)) {
        CompositionLocalProvider(
            LocalMarkdownPreviewStyles provides styles,
            LocalCodeTheme provides codeTheme,
        ) {
            Column(
                Modifier.fillMaxWidth().onGloballyPositioned { onRootHeight(it.size.height.toFloat()) },
            ) {
                RenderBlocks(blocks, onBlockPositioned = onBlockPositioned)
            }
        }
    }
}

/** Asserts two pixel measurements match within layout rounding tolerance. */
private fun assertClose(expected: Float, actual: Float) {
    assertTrue(abs(expected - actual) <= 0.01f, "expected $expected but was $actual")
}

/** Returns the rows in [colors] whose pixel equals [color]. */
private fun rowsWithColor(colors: List<Int>, color: Int): List<Int> =
    colors.withIndex().filter { it.value == color }.map { it.index }

class MarginCollapseComposeTest {
    @Test
    /** Verifies Chocolate renders a 20px gap above and below a quote between paragraphs. */
    fun `collapses chocolate paragraph and quote margins in compose`() {
        val styles = previewStylesFor(MarkdownThemeId.CHOCOLATE)
        val before = paragraph("Before")
        val quoted = paragraph("Quoted")
        val quoteBlock = MarkdownBlock.BlockQuote(listOf(quoted))
        val after = paragraph("After")
        val blocks = listOf(before, quoteBlock, after)
        val rendered = renderDocument(blocks, styles)
        val paragraphHeight = measureBlockHeight(styles) { Paragraph(before) }
        val quoteHeight = measureBlockHeight(styles) { BlockQuote(quoteBlock) }

        assertClose(0f, rendered.tops.getValue(0))
        assertClose(paragraphHeight + 20f, rendered.tops.getValue(1))
        assertClose(rendered.tops.getValue(1) + quoteHeight + 20f, rendered.tops.getValue(2))

        val colors = columnColors(blocks, styles, x = 8)
        val quoteTop = (paragraphHeight + 20f).toInt()
        assertEquals(WHITE, colors[quoteTop - 1])
        assertTrue(colors[quoteTop] != WHITE)
    }

    @Test
    /** Verifies a padding-free quote collapses child margins through its edges, while padding or a border blocks them. */
    fun `collapses quote child margins unless padding or border blocks`() {
        val collapsedStyles = quoteStyles(quotePaddingTop = 0, quotePaddingBottom = 0)
        val collapsedBlock = MarkdownBlock.BlockQuote(listOf(MarkdownBlock.HorizontalRule))
        val collapsed = renderDocument(listOf(collapsedBlock), collapsedStyles)

        assertClose(20f, collapsed.tops.getValue(0))
        assertClose(44f, collapsed.rootHeight)
        assertEquals((20..23).toList(), rowsWithColor(columnColors(listOf(collapsedBlock), collapsedStyles), GREEN))

        val paddedStyles = quoteStyles(quotePaddingTop = 5, quotePaddingBottom = 7)
        val padded = renderDocument(listOf(collapsedBlock), paddedStyles)
        assertClose(20f, padded.tops.getValue(0))
        assertClose(20f + 36f + 20f, padded.rootHeight)
        assertEquals((20..55).toList(), rowsWithColor(columnColors(listOf(collapsedBlock), paddedStyles), GREEN))

        val borderedStyles = quoteStyles(quotePaddingTop = 0, quotePaddingBottom = 0).copy(
            quoteHasBoxBorder = true,
            quoteBorderWidth = 1.dp,
            quoteBorder = Color.Transparent,
        )
        val bordered = renderDocument(listOf(collapsedBlock), borderedStyles)
        assertClose(20f, bordered.tops.getValue(0))
        assertClose(20f + 24f + 20f, bordered.rootHeight)
        assertEquals((20..43).toList(), rowsWithColor(columnColors(listOf(collapsedBlock), borderedStyles), GREEN))
    }

    @Test
    /** Verifies mixed positive and negative adjacent margins collapse to positive plus negative extremes. */
    fun `collapses mixed sign sibling margins in compose`() {
        val table = tableBlock()
        val styles = tableStyles().copy(
            tableTopMargin = 0.dp,
            tableBottomMargin = 20.dp,
            ruleVerticalMargin = -5,
            ruleIsGradient = false,
            ruleGradient = emptyList(),
            ruleSolidColor = Color(0xFFE00000),
            ruleHeight = 4.dp,
            ruleWidthFraction = 1f,
        )
        val blocks = listOf(table, MarkdownBlock.HorizontalRule)
        val rendered = renderDocument(blocks, styles)
        val tableHeight = measureBlockHeight(styles) { Table(table) }

        assertClose(0f, rendered.tops.getValue(0))
        assertClose(tableHeight + 15f, rendered.tops.getValue(1))
        assertClose(tableHeight + 14f, rendered.rootHeight)

        val colors = columnColors(blocks, styles)
        val ruleTop = (tableHeight + 15f).toInt()
        assertEquals(WHITE, colors[ruleTop - 1])
        assertEquals(RED, colors[ruleTop])
    }

    @Test
    /** Verifies all-negative adjacent margins collapse to the most negative value and overlap in Compose. */
    fun `collapses all negative sibling margins in compose`() {
        val table = tableBlock()
        val styles = tableStyles().copy(
            tableTopMargin = 0.dp,
            tableBottomMargin = (-10).dp,
            ruleVerticalMargin = -15,
            ruleIsGradient = false,
            ruleGradient = emptyList(),
            ruleSolidColor = Color(0xFFE00000),
            ruleHeight = 4.dp,
            ruleWidthFraction = 1f,
        )
        val blocks = listOf(table, MarkdownBlock.HorizontalRule)
        val rendered = renderDocument(blocks, styles)
        val tableHeight = measureBlockHeight(styles) { Table(table) }

        assertClose(0f, rendered.tops.getValue(0))
        assertClose(tableHeight - 15f, rendered.tops.getValue(1))
        assertClose(tableHeight, rendered.rootHeight)

        val colors = columnColors(blocks, styles)
        val ruleTop = (tableHeight - 15f).toInt()
        assertTrue(rowsWithColor(colors, BLUE).any { it < ruleTop })
        assertTrue(ruleTop < tableHeight.toInt())
        for (row in ruleTop until ruleTop + 4) {
            assertEquals(RED, colors[row], "row $row should show the overlapping rule")
        }
    }

    @Test
    /** Verifies an empty paragraph collapses through and contributes its margins to the collapsed gap. */
    fun `collapses empty paragraph through into the sibling gap in compose`() {
        val styles = previewStylesFor(MarkdownThemeId.GITHUB).copy(
            paragraphTopMargin = 30,
            paragraphBottomMargin = 30,
            ruleIsGradient = false,
            ruleGradient = emptyList(),
            ruleSolidColor = Color(0xFFE00000),
            ruleHeight = 4.dp,
            ruleWidthFraction = 1f,
            ruleVerticalMargin = 10,
        )
        val blocks = listOf(
            MarkdownBlock.HorizontalRule,
            MarkdownBlock.Paragraph(emptyList()),
            MarkdownBlock.HorizontalRule,
        )
        val rendered = renderDocument(blocks, styles)

        assertClose(10f, rendered.tops.getValue(0))
        assertClose(44f, rendered.tops.getValue(2))
        assertClose(58f, rendered.rootHeight)

        val colors = columnColors(blocks, styles)
        assertEquals((10..13) + (44..47), rowsWithColor(colors, RED))
    }

    @Test
    /** Verifies nested quote margins collapse through both quote edges into a single outer margin. */
    fun `collapses nested quote margins in compose`() {
        val styles = previewStylesFor(MarkdownThemeId.GITHUB).copy(
            quoteHasBackground = true,
            quoteBackground = Color(0xFF00AA00),
            quoteNestedBackground = Color(0xFFE00000),
            quoteNestedShadowElevation = 0.dp,
            quoteBorderWidth = 0.dp,
            quoteCornerRadius = 0.dp,
            quoteShadowElevation = 0.dp,
            quoteBoxShadow = null,
            quoteHasMarks = false,
            quoteMinHeight = 0.dp,
            quoteHorizontalMargin = 0,
            quotePaddingStart = 0,
            quotePaddingEnd = 0,
            quotePaddingTop = 0,
            quotePaddingBottom = 0,
            quoteVerticalMargin = 20,
            quoteNestedVerticalMargin = 30,
            quoteParagraphTopMargin = 6,
            quoteParagraphBottomMargin = 6,
            ruleIsGradient = false,
            ruleGradient = emptyList(),
            ruleSolidColor = Color.Transparent,
            ruleHeight = 4.dp,
            ruleWidthFraction = 1f,
            ruleVerticalMargin = 6,
        )
        val blocks = listOf(
            MarkdownBlock.BlockQuote(
                listOf(
                    MarkdownBlock.BlockQuote(listOf(MarkdownBlock.HorizontalRule)),
                ),
            ),
        )
        val rendered = renderDocument(blocks, styles)

        assertClose(30f, rendered.tops.getValue(0))
        assertClose(64f, rendered.rootHeight)
        val colors = columnColors(blocks, styles)
        assertEquals((30..33).toList(), rowsWithColor(colors, NESTED_RED))
        assertEquals(WHITE, colors[29])
        assertEquals(WHITE, colors[34])
    }

    @Test
    /** Verifies a single block keeps both its leading top margin and trailing bottom margin. */
    fun `preserves first top and last bottom margins in compose`() {
        val styles = previewStylesFor(MarkdownThemeId.GITHUB).copy(
            ruleIsGradient = false,
            ruleGradient = emptyList(),
            ruleSolidColor = Color(0xFFE00000),
            ruleHeight = 4.dp,
            ruleWidthFraction = 1f,
            ruleVerticalMargin = 20,
        )
        val blocks = listOf(MarkdownBlock.HorizontalRule)
        val rendered = renderDocument(blocks, styles)

        assertClose(20f, rendered.tops.getValue(0))
        assertClose(44f, rendered.rootHeight)
        assertEquals((20..23).toList(), rowsWithColor(columnColors(blocks, styles), RED))
    }

    @Test
    /** Verifies Hydrogen paragraph and bordered heading margins collapse with adjacent margins. */
    fun `collapses hydrogen paragraph and heading margins in compose`() {
        val styles = previewStylesFor(MarkdownThemeId.HYDROGEN)
        val first = paragraph("First")
        val heading = MarkdownBlock.Heading(2, listOf(MarkdownInline.Text("Section")))
        val last = paragraph("Last")
        val rendered = renderDocument(listOf(first, heading, last), styles)
        val paragraphHeight = measureBlockHeight(styles) { Paragraph(first) }
        val headingHeight = measureBlockHeight(styles) { Heading(heading) }

        assertClose(22f, rendered.tops.getValue(0))
        assertClose(22f + paragraphHeight + 22f, rendered.tops.getValue(1))
        assertClose(rendered.tops.getValue(1) + headingHeight + 22f, rendered.tops.getValue(2))
    }

    @Test
    /** Verifies code block margins collapse with adjacent horizontal-rule margins. */
    fun `collapses code block and rule margins in compose`() {
        val codeTheme = DEFAULT_CODE_THEME.copy(backgroundRgb = 0x00AA00, codeRgb = 0x000000)
        val styles = previewStylesFor(MarkdownThemeId.GITHUB).copy(
            codeBlockTopMargin = 30,
            codeBlockBottomMargin = 30,
            codeBlockPaddingVertical = 10,
            codeBlockPaddingHorizontal = 0,
            codeBlockBorderWidth = 0.dp,
            codeBlockShadowElevation = 0.dp,
            codeBlockCornerShape = RoundedCornerShape(0.dp),
            codeBlockHasWindowHeader = false,
            codeBlockHasLangLabel = false,
            ruleIsGradient = false,
            ruleGradient = emptyList(),
            ruleSolidColor = Color(0xFFE00000),
            ruleHeight = 4.dp,
            ruleWidthFraction = 1f,
            ruleVerticalMargin = 10,
        )
        val codeBlock = MarkdownBlock.CodeBlock(language = null, code = "")
        val blocks = listOf(MarkdownBlock.HorizontalRule, codeBlock, MarkdownBlock.HorizontalRule)
        val rendered = renderDocument(blocks, styles, codeTheme)
        val codeHeight = measureBlockHeight(styles, codeTheme) { CodeBlock(codeBlock) }

        assertClose(10f, rendered.tops.getValue(0))
        assertClose(10f + 4f + 30f, rendered.tops.getValue(1))
        assertClose(44f + codeHeight + 30f, rendered.tops.getValue(2))
        assertClose(88f + codeHeight, rendered.rootHeight)
    }

    @Test
    /** Verifies list margins collapse with adjacent horizontal-rule margins. */
    fun `collapses list and rule margins in compose`() {
        val styles = previewStylesFor(MarkdownThemeId.GITHUB).copy(
            listTopMargin = 30,
            listBottomMargin = 30,
            listPaddingStart = 0,
            listItemTopMargin = 0,
            ruleIsGradient = false,
            ruleGradient = emptyList(),
            ruleSolidColor = Color(0xFFE00000),
            ruleHeight = 4.dp,
            ruleWidthFraction = 1f,
            ruleVerticalMargin = 10,
        )
        val listBlock = MarkdownBlock.ListBlock(
            ordered = false,
            items = listOf(ListItem(listOf(MarkdownInline.Text("item")))),
        )
        val blocks = listOf(MarkdownBlock.HorizontalRule, listBlock, MarkdownBlock.HorizontalRule)
        val rendered = renderDocument(blocks, styles)
        val listHeight = measureBlockHeight(styles) { ListBlock(listBlock) }

        assertClose(10f, rendered.tops.getValue(0))
        assertClose(44f, rendered.tops.getValue(1))
        assertClose(44f + listHeight + 30f, rendered.tops.getValue(2))
        assertClose(88f + listHeight, rendered.rootHeight)
    }

    @Test
    /** Verifies table margins collapse with adjacent horizontal-rule margins. */
    fun `collapses table and rule margins in compose`() {
        val table = tableBlock()
        val styles = tableStyles().copy(
            tableTopMargin = 30.dp,
            tableBottomMargin = 30.dp,
            ruleVerticalMargin = 10,
            ruleIsGradient = false,
            ruleGradient = emptyList(),
            ruleSolidColor = Color(0xFFE00000),
            ruleHeight = 4.dp,
            ruleWidthFraction = 1f,
        )
        val blocks = listOf(MarkdownBlock.HorizontalRule, table, MarkdownBlock.HorizontalRule)
        val rendered = renderDocument(blocks, styles)
        val tableHeight = measureBlockHeight(styles) { Table(table) }

        assertClose(10f, rendered.tops.getValue(0))
        assertClose(44f, rendered.tops.getValue(1))
        assertClose(44f + tableHeight + 30f, rendered.tops.getValue(2))
        assertClose(88f + tableHeight, rendered.rootHeight)
    }

    /** Builds single-line paragraph content for Compose margin tests. */
    private fun paragraph(text: String): MarkdownBlock.Paragraph =
        MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text(text))))

    /** Builds a solid green quote style with configurable padding for collapse tests. */
    private fun quoteStyles(quotePaddingTop: Int, quotePaddingBottom: Int): MarkdownPreviewStyles =
        previewStylesFor(MarkdownThemeId.GITHUB).copy(
            quoteHasBackground = true,
            quoteBackground = Color(0xFF00AA00),
            quoteBorderWidth = 0.dp,
            quoteCornerRadius = 0.dp,
            quoteShadowElevation = 0.dp,
            quoteBoxShadow = null,
            quoteHasMarks = false,
            quoteMinHeight = 0.dp,
            quoteHorizontalMargin = 0,
            quotePaddingTop = quotePaddingTop,
            quotePaddingBottom = quotePaddingBottom,
            quoteVerticalMargin = 20,
            quoteNestedVerticalMargin = 20,
            ruleIsGradient = false,
            ruleGradient = emptyList(),
            ruleSolidColor = Color.Transparent,
            ruleHeight = 4.dp,
            ruleWidthFraction = 1f,
            ruleVerticalMargin = 10,
        )

    /** Builds a full-width blue table style with deterministic empty-cell padding. */
    private fun tableStyles(): MarkdownPreviewStyles =
        previewStylesFor(MarkdownThemeId.GITHUB).copy(
            tableTopMargin = 0.dp,
            tableBottomMargin = 0.dp,
            tableBackground = Color(0xFF0000FF),
            tableBorderWidth = 0.dp,
            tableShadowElevation = 0.dp,
            tableCornerRadius = 0.dp,
            tableCellDividerWidth = 0.dp,
            tableFillWidth = true,
            tableHeaderBackground = Color.Transparent,
            tableStripeBackground = Color.Transparent,
            tableCellPaddingHorizontal = 10,
            tableCellPaddingVertical = 10,
            tableBodyContentMinWidth = 0.dp,
            tableFontSize = 10.sp,
            tableLineHeight = 10.sp,
        )

    /** Builds a one-column table with an empty header cell for solid-background measurement. */
    private fun tableBlock(): MarkdownBlock.Table =
        MarkdownBlock.Table(
            header = listOf(listOf(MarkdownInline.Text(""))),
            rows = emptyList(),
        )
}
