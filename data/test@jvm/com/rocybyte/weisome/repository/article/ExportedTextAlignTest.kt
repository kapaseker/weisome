package com.rocybyte.weisome.repository.article

import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.MarkdownDocumentParser
import com.rocybyte.weisome.article.MarkdownThemeId
import com.rocybyte.weisome.article.MarkdownToWechatHtml
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Verifies exported block elements pin `text-align: left` against the paste target's justify default. */
class ExportedTextAlignTest {

    /** Renders markdown and returns the exported HTML. */
    private fun export(markdown: String, theme: MarkdownThemeId = MarkdownThemeId.GITHUB): String =
        MarkdownToWechatHtml.render(MarkdownDocumentParser.parse(markdown), theme, CodeThemeId.GITHUB_LIGHT)

    @Test
    /** Verifies paragraphs declare left alignment so the WeChat editor's justify cannot inherit in. */
    fun `paragraph pins text-align left`() {
        val html = export("hello")
        assertTrue(html.contains("<p style=\"text-align: left; "), html)
    }

    @Test
    /** Verifies list items declare left alignment on the wrapping section. */
    fun `list item pins text-align left`() {
        val html = export("1. 开闭原则: https://example.com/very-long-path")
        assertTrue(html.contains("<section style=\"text-align: left; "), html)
    }

    @Test
    /** Verifies the pinned left is declared before the theme css so a centered heading stays centered. */
    fun `theme centered heading still wins`() {
        val html = export("# 引用", MarkdownThemeId.CYAN)
        val left = html.indexOf("text-align: left")
        val center = html.indexOf("text-align: center")
        assertTrue(left >= 0 && center > left, html)
    }
}
