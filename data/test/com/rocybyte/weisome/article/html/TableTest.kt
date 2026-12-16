package com.rocybyte.weisome.article.html

import com.rocybyte.weisome.article.ChocolateExportStyles
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.HydrogenExportStyles
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownInline
import com.rocybyte.weisome.article.MarkdownThemeId
import com.rocybyte.weisome.article.MarkdownToWechatHtml
import com.rocybyte.weisome.article.RimExportStyles
import com.rocybyte.weisome.article.SmartBlueExportStyles
import com.rocybyte.weisome.article.TyporaPaperExportStyles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TableTest {
    @Test
    /** Verifies Hydrogen's scroll container, centered table, and header and cell styles. */
    fun `renders hydrogen table in a scroll container`() {
        val html = renderTable(table("a", "b", "1", "2"), HydrogenExportStyles)

        assertTrue(html.startsWith(
            "<section style=\"max-width: 100%; margin: 0 0 10px; overflow-x: auto;\">" +
                "<table style=\"margin: 0 auto; font-size: 12px; width: auto; border: 2px solid #c6c6c6;\">",
        ))
        assertTrue(html.endsWith("</table></section>"))
        assertTrue(
            html.contains(
                "<th style=\"background: #f6f6f6; color: #000000; text-align: left; padding: 12px 7px; line-height: 24px; font-size: 12px; font-weight: 700;\">a</th>",
            ),
        )
    }

    @Test
    /** Verifies only even body rows carry the striped background across all their cells. */
    fun `stripes only even body rows`() {
        val html = renderTable(table("a", "b", "1", "2", "3"), HydrogenExportStyles)

        val stripedCount = Regex("background: #fcfcfc;").findAll(html).count()
        val plainCount = Regex(
            """min-width: 120px; color: rgba\(46, 36, 36, 0\.87\);">""",
        ).findAll(html).count()

        // Three two-column rows: the middle row stripes both cells, the other four stay plain.
        assertEquals(2, stripedCount)
        assertEquals(4, plainCount)
    }

    @Test
    /** Verifies Rim tables keep the compact font and understated outer border. */
    fun `renders rim table with a compact outer border`() {
        val html = renderTable(table("a", "b", "1", "2"), RimExportStyles)

        assertTrue(html.contains("font-size: 14.4px;"))
        assertTrue(html.contains("font-weight: 700;"))
        assertEquals(1, Regex("border: 1px solid #cccccc;").findAll(html).count())
    }

    @Test
    /** Verifies column markers override the theme on header, body, and striped body cells. */
    fun `exports explicit alignments and theme defaults for every theme`() {
        val markdown = "| L | C | R | Default |\n| :--- | :---: | ---: | --- |\n" +
            "| a | b | c | d |\n| e | f | g | h |"
        val cells = Regex("""<t[hd] style="([^"]*)">[^<]*</t[hd]>""")
        val alignment = Regex("""text-align:\s*(\w+);""")
        val unmarkedMarkdown = markdown.replace("| :--- | :---: | ---: | --- |", "| --- | --- | --- | --- |")

        for (theme in MarkdownThemeId.entries) {
            val html = MarkdownToWechatHtml.render(markdown, theme, CodeThemeId.GITHUB_LIGHT)
            val unmarkedHtml = MarkdownToWechatHtml.render(unmarkedMarkdown, theme, CodeThemeId.GITHUB_LIGHT)
            val unmarkedRows = cells.findAll(unmarkedHtml).map { it.groupValues[1] }.toList().chunked(4)
            val rows = cells.findAll(html).map { it.groupValues[1] }.toList().chunked(4)

            assertEquals(3, rows.size, "$theme row count")
            for ((rowIndex, row) in rows.withIndex()) {
                assertEquals(4, row.size, "$theme column count")
                // Chocolate's thead tr th rule forces centered headers over explicit column markers.
                val expected = if (theme == MarkdownThemeId.CHOCOLATE && rowIndex == 0) {
                    List(3) { listOf("center") }
                } else {
                    listOf(listOf("left"), listOf("center"), listOf("right"))
                }
                assertEquals(
                    expected,
                    row.take(3).map { css -> alignment.findAll(css).map { it.groupValues[1] }.toList() },
                    "$theme alignment declarations in row $rowIndex",
                )
                assertEquals(unmarkedRows[rowIndex][3], row[3], "$theme unmarked column in row $rowIndex")
            }
        }
    }

    @Test
    /** Verifies Paper uses interior borders without duplicating the table's right and bottom edges. */
    fun `exports paper table dividers only at interior edges`() {
        val html = renderTable(table("a", "b", "first", "last"), TyporaPaperExportStyles)
        val cellStyles = Regex("""<t[hd] style="([^"]*)">""").findAll(html).map { it.groupValues[1] }.toList()
        val right = "border-right: 1px solid #e8e0cf;"
        val bottom = "border-bottom: 1px solid #e8e0cf;"

        assertEquals(listOf(true, false, true, false, true, false), cellStyles.map { right in it })
        assertEquals(listOf(true, true, true, true, false, false), cellStyles.map { bottom in it })
        assertTrue("border: 1px solid #e8e0cf;" in html.substringBefore("<thead>"))
    }

    @Test
    /** Verifies Chocolate cells use border-box sizing and bold headers while keeping the 14px floor. */
    fun `renders chocolate table with border-box cells and bold headers`() {
        val html = renderTable(table("a", "b", "1", "2"), ChocolateExportStyles)

        assertTrue(html.contains("font-size: 14px; font-weight: bold; box-sizing: border-box;"))
        assertTrue(html.contains("font-size: 14px; color: #412c0c; box-sizing: border-box;"))
    }

    @Test
    /** Verifies SmartBlue uses a scroll container, collapsed cell borders, and native default header alignment. */
    fun `exports the smart blue table in its own scroll container`() {
        val html = renderTable(table("a", "b", "first", "second"), SmartBlueExportStyles)

        assertTrue(html.startsWith(
            "<section style=\"max-width: 100%; margin: 16px 0; overflow-x: auto;\">" +
                "<table style=\"border-collapse: collapse; width: auto;\">",
        ))
        assertTrue(html.endsWith("</table></section>"))
        assertEquals(6, Regex("border: 1px solid #dfe2e5;").findAll(html).count())
        assertTrue("background: #f6f8fa;" in html)
        assertTrue("text-align:" !in html)
    }

    /** Builds a two-column table from alternating header and row cell texts. */
    private fun table(headerLeft: String, headerRight: String, vararg rows: String): MarkdownBlock.Table {
        val header = listOf(
            listOf(MarkdownInline.Text(headerLeft)),
            listOf(MarkdownInline.Text(headerRight)),
        )
        val body = rows.map { listOf(listOf(MarkdownInline.Text(it)), listOf(MarkdownInline.Text(it))) }
        return MarkdownBlock.Table(header, body)
    }
}
