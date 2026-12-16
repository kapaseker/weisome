package com.rocybyte.weisome.article.html

import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownExportStyles
import com.rocybyte.weisome.article.TableColumnAlignment

private val textAlignDeclaration = Regex("""(?i)(^|(?<=;))\s*text-align\s*:[^;]*;?""")

/** Renders a GFM table; even body rows carry the striped background inline CSS cannot express. */
internal fun renderTable(block: MarkdownBlock.Table, styles: MarkdownExportStyles): String {
    val header = block.header.mapIndexed { column, cell ->
        val baseCss = if (styles.tableHeaderFollowsColumnAlignment) {
            styles.thCss.withColumnAlignment(block.columnAlignments.getOrNull(column))
        } else {
            styles.thCss
        }
        val css = baseCss
            .withCellDividers(styles.tableCellDividerCss, right = column < block.header.lastIndex, bottom = true)
        "<th style=\"$css\">${renderInline(cell, styles, imageShadow = false)}</th>"
    }.joinToString("")
    val rows = block.rows.mapIndexed { index, row ->
        val cellCss = if (index % 2 == 1) styles.stripedTdCss else styles.tdCss
        val cells = row.mapIndexed { column, cell ->
            val css = cellCss
                .withColumnAlignment(block.columnAlignments.getOrNull(column))
                .withCellDividers(styles.tableCellDividerCss, right = column < row.lastIndex, bottom = index < block.rows.lastIndex)
            "<td style=\"$css\">${renderInline(cell, styles, imageShadow = false)}</td>"
        }.joinToString("")
        "<tr>$cells</tr>"
    }.joinToString("")
    val table = "<table style=\"${styles.tableCss}\"><thead><tr>$header</tr></thead><tbody>$rows</tbody></table>"
    val containerCss = styles.tableContainerCss ?: return table
    return "<section style=\"$containerCss\">$table</section>"
}

/** Adds only the requested interior edges as inline border declarations. */
private fun String.withCellDividers(dividerCss: String?, right: Boolean, bottom: Boolean): String {
    if (dividerCss == null) return this
    return buildString {
        append(this@withCellDividers)
        if (right) append(" border-right: $dividerCss;")
        if (bottom) append(" border-bottom: $dividerCss;")
    }
}

/** Overrides the theme declaration for an explicitly aligned column. */
private fun String.withColumnAlignment(alignment: TableColumnAlignment?): String {
    if (alignment == null) return this
    val themeCss = replace(textAlignDeclaration, "").trim()
    val declarations = themeCss.trimEnd(';')
    val alignmentCss = "text-align: ${alignment.name.lowercase()};"
    return if (declarations.isEmpty()) alignmentCss else "$declarations; $alignmentCss"
}
