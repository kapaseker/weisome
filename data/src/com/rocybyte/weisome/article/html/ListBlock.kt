package com.rocybyte.weisome.article.html

import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownExportStyles

/** Renders an ordered or unordered list block with nested and task items. */
internal fun renderListBlock(block: MarkdownBlock.ListBlock, styles: MarkdownExportStyles): String =
    renderList(block, styles.listCss, styles)

/** Renders a nested list with the tighter margin the theme defines for lists inside list items. */
private fun renderNestedList(block: MarkdownBlock.ListBlock, styles: MarkdownExportStyles): String =
    renderList(block, styles.nestedListCss, styles)

/**
 * Renders one list level; nested items recurse with the nested margin override.
 * Item text styles move onto a wrapping `<section>` (mdnice pattern): the WeChat editor splits a
 * `<li>` with several direct inline children into one paragraph per child, so all inline content
 * must sit under a single block child.
 */
private fun renderList(block: MarkdownBlock.ListBlock, containerCss: String, styles: MarkdownExportStyles): String {
    val tag = if (block.ordered) "ol" else "ul"
    val items = block.items.joinToString("") { item ->
        val itemCss = if (block.ordered) {
            styles.orderedListItemCss
        } else {
            styles.listItemCss
        }
        val liCss = if (item.task != null) " style=\"${styles.taskItemPrefixCss}\"" else ""
        val marker = when (item.task) {
            true -> "\u2611 "
            false -> "\u2610 "
            null -> ""
        }
        val nested = item.child?.let { renderNestedList(it, styles) }.orEmpty()
        // text-align: left is pinned so the paste target's justified default cannot stretch a short
        // first line after a long unbreakable URL wraps to the next line (sparse CJK characters).
        "<li$liCss><section style=\"text-align: left; $itemCss\">$marker${renderInline(item.content, styles)}$nested</section></li>"
    }
    return "<$tag style=\"$containerCss\">$items</$tag>"
}
