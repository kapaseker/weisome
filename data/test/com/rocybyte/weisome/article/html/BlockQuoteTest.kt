package com.rocybyte.weisome.article.html

import com.rocybyte.weisome.article.ChocolateExportStyles
import com.rocybyte.weisome.article.ChocolateQuoteCloseMarkPngBase64
import com.rocybyte.weisome.article.ChocolateQuoteOpenMarkPngBase64
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.CodeThemes
import com.rocybyte.weisome.article.GitHubExportStyles
import com.rocybyte.weisome.article.HydrogenExportStyles
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownInline
import com.rocybyte.weisome.article.RimExportStyles
import com.rocybyte.weisome.article.SmartBlueExportStyles
import com.rocybyte.weisome.article.TyporaPaperExportStyles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** GitHub Light palette, the default code theme assumed by these renderer tests. */
private val githubLightCode = CodeThemes.forId(CodeThemeId.GITHUB_LIGHT)

class BlockQuoteTest {
    @Test
    /** Verifies blockquotes render quote marks, the hydrogen border, and quote margins. */
    fun `renders decorative quote marks and border`() {
        val html = renderBlockQuote(
            MarkdownBlock.BlockQuote(
                listOf(MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text("Quoted"))))),
            ),
            inQuote = false,
            styles = HydrogenExportStyles,
            codeTheme = githubLightCode,
        )

        assertTrue(html.startsWith("<blockquote style=\"position: relative; color: #666666; padding: 5px 23px 1px; margin: 22px 0; border-left: 4px solid #cbcbcb; background-color: rgba(200, 200, 200, 0.12);\">"))
        assertTrue(html.contains("<span style=\"position: absolute; font-size: 24px; font-weight: 800; line-height: 24px; color: #cbcbcb; opacity: 0.6; top: 4px; left: 6px;\">\u201C</span>"))
        assertTrue(html.contains("right: 8px; bottom: -8px;\">\u201D</span>"))
        assertTrue(html.contains("<p style=\"text-align: left; font-family: 'Microsoft YaHei', sans-serif; font-size: 16px; line-height: 1.75; margin: 10px 0; color: #666666; word-break: break-word;\">Quoted</p>"))
    }

    @Test
    /** Verifies nested blockquotes switch to the tighter nested margin. */
    fun `renders nested blockquotes with tighter margins`() {
        val html = renderBlockQuote(
            MarkdownBlock.BlockQuote(
                listOf(
                    MarkdownBlock.BlockQuote(
                        listOf(MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text("Deep"))))),
                    ),
                ),
            ),
            inQuote = true,
            styles = HydrogenExportStyles,
            codeTheme = githubLightCode,
        )

        assertTrue(html.startsWith("<blockquote style=\"position: relative; color: #666666; padding: 5px 23px 1px; margin: 10px 0;"))
    }

    @Test
    /** Verifies the GitHub theme renders a plain left-border quote without decorative marks. */
    fun `renders github blockquote without marks`() {
        val html = renderBlockQuote(
            MarkdownBlock.BlockQuote(
                listOf(MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text("Quoted"))))),
            ),
            inQuote = false,
            styles = GitHubExportStyles,
            codeTheme = githubLightCode,
        )

        assertEquals(
            "<blockquote style=\"color: #59636e; padding: 0 1em; margin: 0 0 16px; border-left: 0.25em solid #d1d9e0;\">" +
                "<p style=\"text-align: left; font-family: 'Microsoft YaHei', sans-serif; font-size: 16px; line-height: 1.5; margin: 0 0 16px; color: #59636e; word-break: break-word;\">Quoted</p>" +
                "</blockquote>",
            html,
        )
    }

    @Test
    /** Verifies the smart-blue theme renders a tinted quote without decorative marks. */
    fun `renders smart blue blockquote with tinted background`() {
        assertEquals(
            "<blockquote style=\"background: #fff9f9; margin: 30px 0; padding: 2px 20px; border-left: 4px solid #b2aec5;\">" +
                "<p style=\"text-align: left; font-family: 'Microsoft YaHei', sans-serif; font-size: 15px; line-height: 2; margin: 0; color: #666666; word-break: break-word;\">Quoted</p>" +
                "</blockquote>",
            renderBlockQuote(
                MarkdownBlock.BlockQuote(
                    listOf(MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text("Quoted"))))),
                ),
                inQuote = false,
                styles = SmartBlueExportStyles,
                codeTheme = githubLightCode,
            ),
        )
    }

    @Test
    /** Verifies Paper quotes render as rounded cards with one oversized opening mark. */
    fun `renders typora paper quote card`() {
        val html = renderBlockQuote(
            MarkdownBlock.BlockQuote(
                listOf(MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text("Quoted"))))),
            ),
            inQuote = false,
            styles = TyporaPaperExportStyles,
            codeTheme = githubLightCode,
        )

        assertTrue(html.startsWith("<section style=\""))
        assertTrue(html.endsWith("</section>"))
        assertTrue(!html.contains("<blockquote"))
        assertTrue(html.contains("padding: 12px;"))
        assertTrue(html.contains("margin: 16px 8px;"))
        assertTrue(html.contains("border-left: 0;"))
        assertTrue(html.contains("<img src=\"data:image/png;base64,"))
        assertTrue(html.contains("width: 22px; height: 18px; margin: 0 0 4px;"))
        assertTrue(!html.contains("height: 32px; overflow: hidden;"))
        assertTrue(html.contains("border-radius: 10px"))
        assertTrue(html.contains("box-shadow: 0 4px 12px rgba(62, 48, 22, 0.10)"))
        assertEquals(0, html.count { it == '\u201c' })
        assertEquals(0, html.count { it == '\u201d' })
    }

    @Test
    /** Verifies Chocolate quotes use section tags so the paste target does not add its blockquote line. */
    fun `renders chocolate quote as section card`() {
        val html = renderBlockQuote(
            MarkdownBlock.BlockQuote(
                listOf(MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text("Quoted"))))),
            ),
            inQuote = false,
            styles = ChocolateExportStyles,
            codeTheme = githubLightCode,
        )

        assertTrue(html.startsWith("<section style=\""))
        assertTrue(html.endsWith("</section>"))
        assertTrue(!html.contains("<blockquote"))
        assertTrue(html.contains("border-radius: 10px;"))
        assertTrue(html.contains("border: 1px solid #ffd87a;"))
        assertTrue(html.contains("background-color: rgba(189, 134, 0, 0.5);"))
        assertTrue(
            html.contains(
                "<img src=\"data:image/png;base64,$ChocolateQuoteOpenMarkPngBase64\" alt=\"\" " +
                    "width=\"14\" height=\"12\" style=\"display: block; width: 14px; height: 12px; " +
                    "margin: -12px 0 -12px -15px;\"/>",
            ),
        )
        assertTrue(
            html.contains(
                "<img src=\"data:image/png;base64,$ChocolateQuoteCloseMarkPngBase64\" alt=\"\" " +
                    "width=\"14\" height=\"12\" style=\"display: block; width: 14px; height: 12px; " +
                    "margin: -1px -10px -12px auto;\"/>",
            ),
        )
        assertTrue(!html.contains("position: absolute"))
        assertEquals(0, html.count { it == '\u275d' })
        assertEquals(0, html.count { it == '\u275e' })
    }

    @Test
    /** Verifies Rim quotes use the simple purple border without decorative marks or a fill. */
    fun `renders rim quote with a purple left border`() {
        assertEquals(
            "<blockquote style=\"margin: 14.4px 0; padding: 0 15px 0 17px; border-left: 3px solid #4e3e8b;\">" +
                "<p style=\"text-align: left; font-family: 'Microsoft YaHei', sans-serif; font-size: 18px; line-height: 1.7; margin: 14.4px 0; color: #13202c; word-break: break-word;\">Quoted</p>" +
                "</blockquote>",
            renderBlockQuote(
                MarkdownBlock.BlockQuote(
                    listOf(MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text("Quoted"))))),
                ),
                inQuote = false,
                styles = RimExportStyles,
                codeTheme = githubLightCode,
            ),
        )
    }
}
