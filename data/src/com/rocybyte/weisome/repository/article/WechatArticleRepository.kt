package com.rocybyte.weisome.repository.article

import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.MarkdownDocumentParser
import com.rocybyte.weisome.article.MarkdownToWechatHtml
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownDocument
import com.rocybyte.weisome.article.MarkdownThemeId
import com.rocybyte.weisome.repository.code.CodeHighlightRepo
import kotlin.coroutines.cancellation.CancellationException

class WechatArticleRepository(
    private val codeHighlightRepo: CodeHighlightRepo,
    private val writeHtml: suspend (String) -> Unit,
) : WechatArticleRepo {
    /** Parses Markdown for display by the shared article preview. */
    override fun preview(markdown: String, codeTheme: CodeThemeId): MarkdownDocument =
        MarkdownDocumentParser.parse(markdown).withCodeHighlights(codeTheme)

    /** Renders the article and reports whether the platform clipboard accepted the HTML. */
    override suspend fun copyAsHtml(markdown: String, codeTheme: CodeThemeId, markdownTheme: MarkdownThemeId): Boolean =
        try {
            writeHtml(MarkdownToWechatHtml.render(preview(markdown, codeTheme), markdownTheme, codeTheme))
            true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }

    /** Enriches supported code blocks with the shared renderer-neutral highlight spans. */
    private fun MarkdownDocument.withCodeHighlights(codeTheme: CodeThemeId): MarkdownDocument = copy(
        blocks = blocks.map { block ->
            val language = (block as? MarkdownBlock.CodeBlock)?.language
            if (block is MarkdownBlock.CodeBlock && language != null) {
                block.copy(highlights = codeHighlightRepo.highlight(language, block.code, codeTheme))
            } else {
                block
            }
        },
    )
}
