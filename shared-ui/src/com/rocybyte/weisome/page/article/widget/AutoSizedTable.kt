package com.rocybyte.weisome.page.article.widget

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.MultiParagraphIntrinsics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownInline
import com.rocybyte.weisome.ui.LocalWeiSomeTextStyle
import kotlin.math.ceil

/** Fits columns to their contents and exposes any remaining horizontal overflow locally. */
@Composable
internal fun AutoSizedTable(block: MarkdownBlock.Table, styles: MarkdownPreviewStyles) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val textMeasurer = rememberTextMeasurer()
    val baseTextStyle = LocalWeiSomeTextStyle.current

    val widthRanges = remember(block, styles, density, fontFamilyResolver, textMeasurer, baseTextStyle) {
        val bodyStyle = baseTextStyle.merge(TextStyle(fontSize = styles.tableFontSize))
        val headerStyle = baseTextStyle.merge(
            TextStyle(fontSize = styles.tableHeaderFontSize ?: styles.tableFontSize, fontWeight = styles.tableHeaderFontWeight),
        )
        val codePadding = with(density) { 6.dp.roundToPx() * 2 + 1.dp.roundToPx() }
        val cellPadding = with(density) { styles.tableCellPaddingHorizontal.dp.roundToPx() * 2 }
        val bodyMinWidth = with(density) { styles.tableBodyContentMinWidth.roundToPx() } + cellPadding

        /** Measures the shortest wrapping width and the single-line width for one cell. */
        fun measureCell(cell: List<MarkdownInline>, style: TextStyle): IntRange {
            val placeholders = mutableListOf<AnnotatedString.Range<Placeholder>>()
            val text = buildAnnotatedString {
                cell.forEach { inline ->
                    when (inline) {
                        is MarkdownInline.Text -> append(inline.value)
                        is MarkdownInline.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(inline.value) }
                        is MarkdownInline.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(inline.value) }
                        is MarkdownInline.Strikethrough -> append(inline.value)
                        is MarkdownInline.Link -> append(inline.text)
                        is MarkdownInline.Code, is MarkdownInline.Image -> {
                            val width = if (inline is MarkdownInline.Code) {
                                val codeStyle = baseTextStyle.merge(
                                    TextStyle(fontSize = styles.inlineCodeFontSize(style.fontSize), fontStyle = FontStyle.Normal),
                                )
                                val widthPx = textMeasurer.measure(inline.value, codeStyle, maxLines = 1).size.width
                                with(density) { (widthPx + codePadding).toSp() }
                            } else {
                                // Match the initial inline image placeholder before the remote bitmap is loaded.
                                96.sp
                            }
                            placeholders += AnnotatedString.Range(
                                Placeholder(width, style.fontSize, PlaceholderVerticalAlign.TextCenter),
                                length,
                                length + 1,
                            )
                            append('\uFFFC')
                        }
                    }
                }
            }
            // Empty = 不显式指定格式化 locale,由文本引擎回退平台默认;仅影响 locale 敏感断行,不影响表格宽度测量结论。
            val metrics = MultiParagraphIntrinsics(
                text, style, placeholders, density, fontFamilyResolver, softWrap = true, defaultLocaleList = LocaleList.Empty,
            )
            val min = ceil(metrics.minIntrinsicWidth).toInt() + cellPadding
            val preferred = ceil(metrics.maxIntrinsicWidth).toInt() + cellPadding
            return min..preferred.coerceAtLeast(min)
        }

        block.header.mapIndexed { column, cell ->
            val header = measureCell(cell, headerStyle)
            block.rows.fold(header) { widths, row ->
                val body = measureCell(row.getOrNull(column).orEmpty(), bodyStyle)
                maxOf(widths.first, body.first, bodyMinWidth)..maxOf(widths.last, body.last, bodyMinWidth)
            }
        }
    }

    val widthModifier = if (styles.tableCentered || styles.tableFillWidth) Modifier.fillMaxWidth() else Modifier
    BoxWithConstraints(widthModifier.padding(top = styles.tableTopMargin, bottom = styles.tableBottomMargin)) {
        val columnWidths = if (styles.tableFillWidth) {
            fillTableColumns(widthRanges, constraints.maxWidth)
        } else {
            fitTableColumns(widthRanges, constraints.maxWidth)
        }
        val widths = columnWidths.map { with(density) { it.toDp() } }
        Column(
            modifier = widthModifier,
            horizontalAlignment = if (styles.tableCentered) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Box(Modifier.horizontalScroll(scroll)) {
                TableGrid(block, styles, columnWidths = widths)
            }
            if (scroll.maxValue > 0) {
                HorizontalScrollbar(
                    adapter = rememberScrollbarAdapter(scroll),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(8.dp),
                )
            }
        }
    }
}

/**
 * Stretches columns to fill [available], mirroring a `width: 100%` auto table layout: content
 * preferred widths anchor the split when they fit and extra space is shared by preferred width;
 * narrower viewports fall back to [fitTableColumns].
 */
internal fun fillTableColumns(widths: List<IntRange>, available: Int): List<Int> {
    val minimum = widths.sumOf { it.first }
    val preferred = widths.sumOf { it.last }
    if (available <= minimum) return widths.map { it.first }
    if (available < preferred) return fitTableColumns(widths, available)

    val extra = available - preferred
    var cumulativePreferred = 0
    var allocated = 0
    return widths.map { width ->
        cumulativePreferred += width.last
        val nextAllocation = (extra.toLong() * cumulativePreferred / preferred).toInt()
        val result = width.last + nextAllocation - allocated
        allocated = nextAllocation
        result
    }
}

/** Shrinks columns toward their wrapping widths, preserving any required horizontal overflow. */
internal fun fitTableColumns(widths: List<IntRange>, available: Int): List<Int> {
    val minimum = widths.sumOf { it.first }
    val preferred = widths.sumOf { it.last }
    if (available >= preferred) return widths.map { it.last }
    if (available <= minimum) return widths.map { it.first }

    val budget = available - minimum
    val flexibility = preferred - minimum
    var cumulativeFlexibility = 0
    var allocated = 0
    return widths.map { width ->
        cumulativeFlexibility += width.last - width.first
        val nextAllocation = (cumulativeFlexibility.toLong() * budget / flexibility).toInt()
        val result = width.first + nextAllocation - allocated
        allocated = nextAllocation
        result
    }
}
