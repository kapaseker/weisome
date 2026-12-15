package com.rocybyte.weisome.article.html

import com.rocybyte.weisome.article.HydrogenExportStyles
import com.rocybyte.weisome.article.ListItem
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownInline
import com.rocybyte.weisome.article.SmartBlueExportStyles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ListBlockTest {
    @Test
    /** Verifies unordered lists use unordered markup and preserve item styling. */
    fun `renders unordered lists with unordered markup`() {
        assertEquals(
            "<ul style=\"padding-left: 28px; margin: 16px 0;\">" +
                "<li><section style=\"text-align: left; font-size: 16px; line-height: 1.75; margin-bottom: 0; color: rgba(46, 36, 36, 0.87);\">One</section></li></ul>",
            renderListBlock(listBlock(ordered = false, "One"), HydrogenExportStyles),
        )
    }

    @Test
    /** Verifies ordered lists add the ordered-list left padding from hydrogen. */
    fun `renders ordered lists with ordered markup`() {
        assertEquals(
            "<ol style=\"padding-left: 28px; margin: 16px 0;\">" +
                "<li><section style=\"text-align: left; font-size: 16px; line-height: 1.75; margin-bottom: 0; color: rgba(46, 36, 36, 0.87); padding-left: 6px;\">First</section></li>" +
                "<li><section style=\"text-align: left; font-size: 16px; line-height: 1.75; margin-bottom: 0; color: rgba(46, 36, 36, 0.87); padding-left: 6px;\">Second</section></li></ol>",
            renderListBlock(listBlock(ordered = true, "First", "Second"), HydrogenExportStyles),
        )
    }

    @Test
    /** Verifies task items drop the list marker and render checkbox glyphs. */
    fun `renders task items without list markers`() {
        val block = MarkdownBlock.ListBlock(
            ordered = false,
            items = listOf(
                ListItem(listOf(MarkdownInline.Text("todo")), task = false),
                ListItem(listOf(MarkdownInline.Text("done")), task = true),
            ),
        )

        val html = renderListBlock(block, HydrogenExportStyles)

        assertTrue(html.contains("<li style=\"list-style: none; "))
        assertTrue(html.contains(">\u2610 todo</section></li>"))
        assertTrue(html.contains(">\u2611 done</section></li>"))
    }

    @Test
    /** Verifies nested lists render inside their parent item with the tighter margin. */
    fun `renders nested lists inside parent items`() {
        val block = MarkdownBlock.ListBlock(
            ordered = false,
            items = listOf(
                ListItem(
                    content = listOf(MarkdownInline.Text("Parent")),
                    child = MarkdownBlock.ListBlock(
                        ordered = false,
                        items = listOf(ListItem(listOf(MarkdownInline.Text("Child")))),
                    ),
                ),
            ),
        )

        val html = renderListBlock(block, HydrogenExportStyles)

        assertTrue(html.contains("Parent<ul style=\"padding-left: 28px; margin: 3px 0 0;\">"))
        assertTrue(html.contains("<li><section style=\"text-align: left; font-size: 16px; line-height: 1.75; margin-bottom: 0; color: rgba(46, 36, 36, 0.87);\">Child</section></li></ul></section></li>"))
    }

    @Test
    /** Verifies bold labels and following text share one section so WeChat keeps them on one line. */
    fun `wraps bold label and trailing text in one section`() {
        val block = MarkdownBlock.ListBlock(
            ordered = false,
            items = listOf(
                ListItem(
                    content = listOf(
                        MarkdownInline.Bold("后台服务的软内存上限"),
                        MarkdownInline.Text("：Android 18 会逐步启用进程级软内存上限。"),
                    ),
                ),
            ),
        )

        val html = renderListBlock(block, HydrogenExportStyles)

        assertEquals(
            "<ul style=\"padding-left: 28px; margin: 16px 0;\"><li><section style=\"text-align: left; font-size: 16px; line-height: 1.75; margin-bottom: 0; color: rgba(46, 36, 36, 0.87);\">" +
                "<strong>后台服务的软内存上限</strong>：Android 18 会逐步启用进程级软内存上限。</section></li></ul>",
            html,
        )
    }

    @Test
    /** Verifies both SmartBlue list types use 30px left padding at the root and when nested. */
    fun `uses thirty px per smart blue list level`() {
        listOf(false, true).forEach { ordered ->
            val block = MarkdownBlock.ListBlock(
                ordered = ordered,
                items = listOf(
                    ListItem(
                        content = listOf(MarkdownInline.Text("Parent")),
                        child = listBlock(ordered = !ordered, "Child"),
                    ),
                ),
            )
            val html = renderListBlock(block, SmartBlueExportStyles)
            val listStyles = "style=\"padding-left: 30px; margin: 15px 0;\""
            val rootTag = if (ordered) "ol" else "ul"
            val childTag = if (ordered) "ul" else "ol"

            assertTrue(html.startsWith("<$rootTag $listStyles>"))
            assertTrue(html.contains("Parent<$childTag $listStyles>"))
        }
    }

    /** Builds a list block containing plain-text items for renderer tests. */
    private fun listBlock(ordered: Boolean, vararg items: String): MarkdownBlock.ListBlock =
        MarkdownBlock.ListBlock(
            ordered = ordered,
            items = items.map { ListItem(listOf(MarkdownInline.Text(it))) },
        )
}
