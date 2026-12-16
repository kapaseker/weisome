package com.rocybyte.weisome.page.article.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocybyte.weisome.article.MarkdownThemeId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class MarkdownPreviewStylesTest {
    @Test
    /** Verifies the Hydrogen heading leaves 10dp below the border and keeps 5dp inside it. */
    fun `maps hydrogen h2 left border padding`() {
        val heading = previewStylesFor(MarkdownThemeId.HYDROGEN).headingSpec(2)

        assertEquals(true, heading.borderLeft)
        assertEquals(5.dp, heading.borderWidth)
        assertEquals(20, heading.top)
        assertEquals(15, heading.bottom)
        assertEquals(5, heading.leftBorderBottomPadding)
    }

    @Test
    /** Verifies SmartBlue configures a heading watermark and excludes both margins from its h2 border. */
    fun `maps smart blue heading decorations`() {
        val styles = previewStylesFor(MarkdownThemeId.SMART_BLUE)
        val h2 = styles.headingSpec(2)

        assertNotNull(styles.h1Watermark)
        assertEquals(4.dp, h2.borderWidth)
        assertEquals(30, h2.top)
        assertEquals(30, h2.bottom)
        assertEquals(0, h2.leftBorderBottomPadding)
    }

    @Test
    /** Verifies SmartBlue applies a 30dp indent at every list level without extra ordered-item padding. */
    fun `uses thirty dp per smart blue list level`() {
        val styles = previewStylesFor(MarkdownThemeId.SMART_BLUE)

        assertEquals(30, styles.listPaddingStart)
        assertEquals(30, styles.nestedListPaddingStart)
        assertEquals(0, styles.orderedItemExtraPaddingStart)
    }

    @Test
    /** Verifies SmartBlue uses its cell grid, vertical margin, and content-based sizing. */
    fun `maps smart blue table layout`() {
        val styles = previewStylesFor(MarkdownThemeId.SMART_BLUE)

        assertEquals(1.dp, styles.tableCellDividerWidth)
        assertEquals(Color(0xFFDFE2E5), styles.tableBorderColor)
        assertEquals(16.dp, styles.tableTopMargin)
        assertEquals(16.dp, styles.tableBottomMargin)
        assertEquals(true, styles.tableAutoSize)
        assertEquals(TextAlign.Center, styles.tableHeaderTextAlign)
    }

    @Test
    /** Verifies Hydrogen's width, centering, spacing, and text defaults. */
    fun `maps hydrogen table layout`() {
        val styles = previewStylesFor(MarkdownThemeId.HYDROGEN)

        assertEquals(true, styles.tableAutoSize)
        assertEquals(true, styles.tableCentered)
        assertEquals(120.dp, styles.tableBodyContentMinWidth)
        assertEquals(0.dp, styles.tableTopMargin)
        assertEquals(10.dp, styles.tableBottomMargin)
        assertEquals(FontWeight.Bold, styles.tableHeaderFontWeight)
    }

    @Test
    /** Verifies Chocolate matches the stylesheet's full cell grid, centered cells, and stretched auto layout. */
    fun `maps chocolate table layout`() {
        val styles = previewStylesFor(MarkdownThemeId.CHOCOLATE)

        assertEquals(1.dp, styles.tableCellDividerWidth)
        assertEquals(true, styles.tableFillWidth)
        assertEquals(true, styles.tableCellsVerticallyCentered)
        assertEquals(false, styles.tableHeaderFollowsColumnAlignment)
        assertEquals(14.sp, styles.tableFontSize)
    }

    @Test
    /** Verifies Chocolate anchors its base64 quote-mark art at the card corners with matching indent. */
    fun `maps chocolate quote mark art`() {
        val styles = previewStylesFor(MarkdownThemeId.CHOCOLATE)
        val open = assertNotNull(styles.quoteOpenMarkArt)
        val close = assertNotNull(styles.quoteCloseMarkArt)

        assertEquals(14.dp, open.width)
        assertEquals(12.dp, open.height)
        assertEquals(5.dp, open.insetX)
        assertEquals(8.dp, open.insetY)
        assertEquals(14.dp, close.width)
        assertEquals(12.dp, close.height)
        assertEquals(10.dp, close.insetX)
        assertEquals(9.dp, close.insetY)
        assertEquals(true, styles.quotePaddingFollowsMark)
        assertEquals(5.dp, styles.quoteMarkInkTop)
        assertEquals(null, styles.quoteMarkImage)
    }

    @Test
    /** Verifies unmarked table headers follow their theme's HTML alignment defaults. */
    fun `uses theme defaults for unmarked table headers`() {
        assertEquals(TextAlign.Center, previewStylesFor(MarkdownThemeId.CHOCOLATE).tableHeaderTextAlign)
        assertEquals(TextAlign.Center, previewStylesFor(MarkdownThemeId.RIM).tableHeaderTextAlign)
        assertEquals(TextAlign.Left, previewStylesFor(MarkdownThemeId.HYDROGEN).tableHeaderTextAlign)
    }

    @Test
    /** Verifies the Rim selector resolves its core typography and color tokens. */
    fun `selects rim preview styles`() {
        val styles = previewStylesFor(MarkdownThemeId.RIM)

        assertEquals(Color(0xFF13202C), styles.bodyColor)
        assertEquals(Color(0xFF3E3282), styles.linkColor)
        assertEquals(18.sp, styles.bodyFontSize)
        assertEquals(30.6.sp, styles.bodyLineHeight)
        assertEquals(34.2.sp, styles.headingFontSize(1))
        assertEquals(FontWeight.Bold, styles.headingFontWeight(1))
    }

    @Test
    /** Verifies the Rim preview keeps the upstream quote, table, and code-frame treatment. */
    fun `maps rim structural styles`() {
        val styles = previewStylesFor(MarkdownThemeId.RIM)

        assertEquals(Color(0xFF4E3E8B), styles.quoteBorder)
        assertEquals(3.dp, styles.quoteBorderWidth)
        assertEquals(Color(0xFFCCCCCC), styles.tableBorderColor)
        assertEquals(1.dp, styles.codeBlockBorderWidth)
        assertEquals(3.dp, styles.inlineCodeCornerRadius)
    }

    @Test
    /** Verifies Paper rounds inline code in body and heading contexts, and uses an integer block size. */
    fun `rounds paper code font sizes`() {
        val styles = previewStylesFor(MarkdownThemeId.TYPORA_PAPER)

        assertEquals(13.sp, styles.inlineCodeFontSize(styles.bodyFontSize))
        assertEquals(listOf(25.sp, 23.sp, 19.sp, 16.sp, 14.sp, 14.sp),
            (1..6).map { styles.inlineCodeFontSize(styles.headingFontSize(it)) })
        assertEquals(14.sp, styles.codeBlockFontSize)
    }

    @Test
    /** Verifies the Paper table has an opaque surface and theme-colored 1dp cell dividers. */
    fun `uses the paper table surface and dividers`() {
        val styles = previewStylesFor(MarkdownThemeId.TYPORA_PAPER)

        assertEquals(Color(0xFFFFFDF8), styles.tableBackground)
        assertEquals(Color(0x1A2B7FD8), styles.tableHeaderBackground)
        assertEquals(1.dp, styles.tableCellDividerWidth)
        assertEquals(Color(0xFFE8E0CF), styles.tableBorderColor)
    }

    @Test
    /** Verifies the Paper preview mirrors the export's nested-quote treatment and mark anchoring. */
    fun `maps paper quote overrides`() {
        val styles = previewStylesFor(MarkdownThemeId.TYPORA_PAPER)

        assertEquals(Color(0xFFFAF6EB), styles.quoteNestedBackground)
        assertEquals(0.dp, styles.quoteNestedShadowElevation)
        assertEquals(0, styles.quoteNestedBottomMargin)
        assertEquals(10.dp, styles.quoteCornerRadius)
        assertEquals(8, styles.quoteHorizontalMargin)
        assertEquals(0.dp, styles.quoteShadowElevation)
        assertEquals(QuoteBoxShadow(4.dp, 12.dp, Color(0x1A3E3016)), styles.quoteBoxShadow)
        assertEquals(null, styles.quoteMarkInkTop)
        kotlin.test.assertNotNull(styles.quoteMarkImage)
        assertEquals(listOf(12, 12, 12, 12), listOf(
            styles.quotePaddingStart, styles.quotePaddingEnd, styles.quotePaddingTop, styles.quotePaddingBottom,
        ))
        assertEquals(false, styles.quotePaddingFollowsMark)
        assertEquals(Color(0xFFE8E0CF), styles.inlineCodeBorderColor)
        assertEquals(37.dp, styles.quoteMinHeight)
        assertEquals(FontWeight.Bold, styles.quoteMarkWeight)
    }

    @Test
    /** Verifies the Cyanosis selector resolves its core typography and color tokens. */
    fun `selects cyanosis preview styles`() {
        val styles = previewStylesFor(MarkdownThemeId.CYANOSIS)

        assertEquals(Color(0xFF353535), styles.bodyColor)
        assertEquals(Color(0xFF005BB7), styles.headingColor)
        assertEquals(Color(0xFF3DA8F5), styles.linkColor)
        assertEquals(Color(0xFFC2185B), styles.inlineCodeColor)
        assertEquals(14.sp, styles.bodyFontSize)
        assertEquals(24.5.sp, styles.bodyLineHeight)
        assertEquals(24.sp, styles.headingFontSize(2))
        assertEquals(FontWeight.Bold, styles.headingFontWeight(2))
    }

    @Test
    /** Verifies the Cyanosis preview keeps the upstream quote, table, and rule treatment. */
    fun `maps cyanosis structural styles`() {
        val styles = previewStylesFor(MarkdownThemeId.CYANOSIS)

        assertEquals(Color(0xFF2196F3), styles.quoteBorder)
        assertEquals(4.dp, styles.quoteBorderWidth)
        assertEquals(Color(0xFFC3E0FD), styles.tableBorderColor)
        assertEquals(Color(0xFFDFF0FF), styles.tableHeaderBackground)
        assertEquals(1.dp, styles.ruleHeight)
        assertEquals(true, styles.ruleIsGradient)
        assertEquals(2.dp, styles.inlineCodeCornerRadius)
    }

    @Test
    /** Verifies the Cyan selector resolves its core typography and color tokens. */
    fun `selects cyan preview styles`() {
        val styles = previewStylesFor(MarkdownThemeId.CYAN)

        assertEquals(Color(0xFF2B2B2B), styles.bodyColor)
        assertEquals(Color(0xFF4DD0E1), styles.headingColor)
        assertEquals(Color(0xFF26C6DA), styles.boldColor)
        assertEquals(15.sp, styles.bodyFontSize)
        assertEquals(30.sp, styles.headingFontSize(1))
        assertEquals(FontWeight.Bold, styles.headingFontWeight(1))
        assertEquals(true, styles.h1Centered)
    }

    @Test
    /** Verifies the Cyan preview keeps the upstream quote marks, table, and solid rule treatment. */
    fun `maps cyan structural styles`() {
        val styles = previewStylesFor(MarkdownThemeId.CYAN)

        assertEquals(Color(0x264DD0E1), styles.quoteBackground)
        assertEquals(Color(0xFF26C6DA), styles.quoteBorder)
        assertEquals(true, styles.quoteHasMarks)
        assertEquals("\u275D", styles.quoteOpenMark)
        assertEquals(Color(0xFFF6F6F6), styles.tableHeaderBackground)
        assertEquals(Color(0x0D4DD0E1), styles.tableStripeBackground)
        assertEquals(false, styles.ruleIsGradient)
        assertEquals(Color(0xFF4DD0E1), styles.ruleSolidColor)
        assertEquals(2.dp, styles.inlineCodeCornerRadius)
    }

    @Test
    /** Verifies the V-Green selector resolves its core typography and color tokens. */
    fun `selects v-green preview styles`() {
        val styles = previewStylesFor(MarkdownThemeId.V_GREEN)

        assertEquals(Color(0xFF333333), styles.bodyColor)
        assertEquals(Color(0xFF333333), styles.headingColor)
        assertEquals(Color(0xFF3EAF7C), styles.linkColor)
        assertEquals(Color(0xFF3EAF7C), styles.boldColor)
        assertEquals(15.sp, styles.bodyFontSize)
        assertEquals(32.sp, styles.headingFontSize(1))
        assertEquals(FontWeight.Bold, styles.headingFontWeight(1))
        assertEquals(true, styles.h1HasPrefix)
        assertEquals(true, styles.linkHasIcon)
    }

    @Test
    /** Verifies the V-Green preview keeps the upstream quote, table, code frame, and rule treatment. */
    fun `maps v-green structural styles`() {
        val styles = previewStylesFor(MarkdownThemeId.V_GREEN)

        assertEquals(Color(0xFF42B983), styles.quoteBorder)
        assertEquals(8.dp, styles.quoteBorderWidth)
        assertEquals(Color(0xFFF8F8F8), styles.quoteBackground)
        assertEquals(Color(0xFF3EAF7C), styles.codeBlockBorderColor)
        assertEquals(2.dp, styles.codeBlockBorderWidth)
        assertEquals(Color(0xFF3EAF7C), styles.tableHeaderBackground)
        assertEquals(Color(0x333EAF7C), styles.tableStripeBackground)
        assertEquals(false, styles.ruleIsGradient)
        assertEquals(3.dp, styles.inlineCodeCornerRadius)
    }

    @Test
    /** Verifies the Ayu selector resolves its core typography and color tokens. */
    fun `selects ayu preview styles`() {
        val styles = previewStylesFor(MarkdownThemeId.AYU)

        assertEquals(Color(0xFF6B6884), styles.bodyColor)
        assertEquals(Color(0xFF4D5255), styles.headingColor)
        assertEquals(Color(0xFFE66700), styles.linkColor)
        assertEquals(16.sp, styles.bodyFontSize)
        assertEquals(25.6.sp, styles.bodyLineHeight)
        assertEquals(24.sp, styles.headingFontSize(1))
        assertEquals(FontWeight.Medium, styles.headingFontWeight(1))
    }

    @Test
    /** Verifies the Ayu preview keeps the Bear quote bar, code frame, and table treatment. */
    fun `maps ayu structural styles`() {
        val styles = previewStylesFor(MarkdownThemeId.AYU)

        assertEquals(Color(0xFFFF6A00), styles.quoteBorder)
        assertEquals(3.2.dp, styles.quoteBorderWidth)
        assertEquals(Color(0xFFBFC1C4), styles.inlineCodeBorderColor)
        assertEquals(4.8.dp, styles.inlineCodeCornerRadius)
        assertEquals(Color(0xFFBFC1C4), styles.codeBlockBorderColor)
        assertEquals(1.dp, styles.codeBlockBorderWidth)
        assertEquals(Color(0xFF272D38), styles.tableHeaderColor)
        assertEquals(FontWeight.Normal, styles.tableHeaderFontWeight)
        assertEquals(Color(0xFFBFC1C4), styles.ruleSolidColor)
    }
}
