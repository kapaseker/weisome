package com.rocybyte.weisome.page.article.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.TableColumnAlignment

/** Renders a GFM table with the active theme's outer border, header fill, and striped rows. */
@Composable
internal fun Table(block: MarkdownBlock.Table) {
    val styles = LocalMarkdownPreviewStyles.current
    if ((styles.tableAutoSize || styles.tableFillWidth) && block.header.isNotEmpty()) {
        AutoSizedTable(block, styles)
    } else {
        TableGrid(block, styles)
    }
}

/** Draws the table with either measured column widths or equal-weight columns. */
@Composable
internal fun TableGrid(
    block: MarkdownBlock.Table,
    styles: MarkdownPreviewStyles,
    columnWidths: List<Dp>? = null,
) {
    val header = block.header
    val rows = block.rows
    val columns = header.size
    val columnTextAlignments = block.columnAlignments.map { it?.toTextAlign() }
    val rowVerticalAlignment = if (styles.tableCellsVerticallyCentered) Alignment.CenterVertically else Alignment.Top
    Column(
        modifier = Modifier
            .shadow(styles.tableShadowElevation, RoundedCornerShape(styles.tableCornerRadius))
            .clip(RoundedCornerShape(styles.tableCornerRadius))
            .background(styles.tableBackground)
            .border(
                width = styles.tableBorderWidth,
                color = styles.tableBorderColor,
                shape = RoundedCornerShape(styles.tableCornerRadius),
            ),
    ) {
        Row(
            verticalAlignment = rowVerticalAlignment,
            modifier = Modifier
                .background(styles.tableHeaderBackground)
                .tableRowDividers(styles, columns, columnWidths, drawBottom = true),
        ) {
            header.forEachIndexed { column, cell ->
                Box(
                    modifier = Modifier
                        .then(if (columnWidths == null) Modifier.weight(1f) else Modifier.width(columnWidths[column]))
                        .padding(
                            horizontal = styles.tableCellPaddingHorizontal.dp,
                            vertical = styles.tableCellPaddingVertical.dp,
                        ),
                ) {
                    InlineMarkdownText(
                        // Claudette renders its column headers uppercased.
                        lines = listOf(if (styles.tableHeaderUppercase) uppercaseInlines(cell) else cell),
                        fontSize = styles.tableHeaderFontSize ?: styles.tableFontSize,
                        lineHeight = styles.tableLineHeight,
                        fontWeight = styles.tableHeaderFontWeight,
                        color = styles.tableHeaderColor,
                        textAlign = if (styles.tableHeaderFollowsColumnAlignment) {
                            columnTextAlignments.getOrNull(column) ?: styles.tableHeaderTextAlign
                        } else {
                            styles.tableHeaderTextAlign
                        },
                    )
                }
            }
        }
        rows.forEachIndexed { index, row ->
            val rowBackground = if (index % 2 == 1) styles.tableStripeBackground else null
            Row(
                verticalAlignment = rowVerticalAlignment,
                modifier = Modifier.then(
                    if (rowBackground != null) Modifier.background(rowBackground) else Modifier,
                ).tableRowDividers(styles, columns, columnWidths, drawBottom = index < rows.lastIndex),
            ) {
                repeat(columns) { columnIndex ->
                    val cell = row.getOrNull(columnIndex) ?: emptyList()
                    Box(
                        modifier = Modifier
                            .then(if (columnWidths == null) Modifier.weight(1f) else Modifier.width(columnWidths[columnIndex]))
                            .padding(
                                horizontal = styles.tableCellPaddingHorizontal.dp,
                                vertical = styles.tableCellPaddingVertical.dp,
                            ),
                    ) {
                        InlineMarkdownText(
                            lines = listOf(cell),
                            fontSize = styles.tableFontSize,
                            lineHeight = styles.tableLineHeight,
                            color = styles.bodyColor,
                            textAlign = columnTextAlignments.getOrNull(columnIndex),
                        )
                    }
                }
            }
        }
    }
}

/** Draws the separators across the full row height, including beside wrapped cells. */
private fun Modifier.tableRowDividers(
    styles: MarkdownPreviewStyles,
    columns: Int,
    columnWidths: List<Dp>?,
    drawBottom: Boolean,
): Modifier {
    if (styles.tableCellDividerWidth == 0.dp || columns == 0) return this

    return drawBehind {
        val width = styles.tableCellDividerWidth.toPx()
        val color = styles.tableBorderColor
        var measuredBoundary = 0
        for (column in 0 until columns - 1) {
            val boundary = if (columnWidths == null) {
                size.width * (column + 1) / columns
            } else {
                measuredBoundary += columnWidths[column].roundToPx()
                measuredBoundary.toFloat()
            }
            drawRect(color, Offset(boundary - width / 2f, 0f), Size(width, size.height))
        }
        if (drawBottom) {
            drawRect(color, Offset(0f, size.height - width), Size(size.width, width))
        }
    }
}

/** Maps explicit Markdown column alignment to its Compose text alignment. */
private fun TableColumnAlignment.toTextAlign(): TextAlign = when (this) {
    TableColumnAlignment.LEFT -> TextAlign.Left
    TableColumnAlignment.CENTER -> TextAlign.Center
    TableColumnAlignment.RIGHT -> TextAlign.Right
}
