package com.rocybyte.weisome.page.article.widget

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.Composable
import com.rocybyte.weisome.article.MarkdownBlock

/**
 * Renders a paragraph block with the active theme's body typography and first-letter rule.
 * When [isLead] is set and the theme defines a lead style, the paragraph directly after an
 * h1 renders larger and one gray step down (claudette's prose-lead).
 */
@Composable
internal fun Paragraph(block: MarkdownBlock.Paragraph, inQuote: Boolean = false, isLead: Boolean = false) {
    val styles = LocalMarkdownPreviewStyles.current
    val lines = if (styles.firstLetterCapitalized) {
        block.lines.mapIndexed { index, line ->
            if (index == 0) capitalizeFirstLetter(line) else line
        }
    } else {
        block.lines
    }
    val lead = isLead && styles.leadFontSize != null
    val color = when {
        lead -> styles.leadColor
        inQuote -> styles.quoteColor
        else -> styles.bodyColor
    }
    InlineMarkdownText(
        lines = lines,
        fontSize = if (lead) styles.leadFontSize else styles.bodyFontSize,
        lineHeight = if (lead) styles.leadLineHeight ?: styles.bodyLineHeight else styles.bodyLineHeight,
        color = color,
        fontFamily = if (inQuote && styles.quoteFontSerif) FontFamily.Serif else null,
    )
}
