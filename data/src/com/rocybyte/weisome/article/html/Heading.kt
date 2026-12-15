package com.rocybyte.weisome.article.html

import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownExportStyles
import com.rocybyte.weisome.article.withWechatTextFont

/**
 * Renders a heading block as a styled heading element with the theme's decorations.
 *
 * @param atDocumentStart true when this heading is the document's first block, which drops the
 * top margin for themes whose stylesheet zeroes the leading block's margin.
 */
internal fun renderHeading(
    block: MarkdownBlock.Heading,
    styles: MarkdownExportStyles,
    atDocumentStart: Boolean = false,
): String {
    val content =
        if (styles.firstLetterCapitalized && block.level in 2..3) capitalizeFirstLetter(block.content) else block.content
    val prefix = styles.headingPrefixHtml(block.level)
    val suffix = styles.headingSuffixHtml(block.level)
    val css = withWechatTextFont(styles.headingCss(block.level, atDocumentStart))
    return "<h${block.level} style=\"$css\">$prefix${renderInline(content, styles, inlineCodeCss = styles.headingInlineCodeCss(block.level))}$suffix</h${block.level}>"
}
