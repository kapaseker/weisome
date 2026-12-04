package com.rocybyte.weisome.graal

import com.rocybyte.weisome.article.ArticleLayoutMode
import com.rocybyte.weisome.repository.article.ArticleLayoutRepo
import com.rocybyte.weisome.repository.article.ArticleRepo
import com.rocybyte.weisome.repository.article.WechatArticleRepo
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import kotlinx.coroutines.runBlocking
import org.koin.core.Koin

/** Exercises production repositories in a dedicated smoke home, including a separate-process reopen. */
internal fun runNativeSmoke(koin: Koin, mode: String) = runBlocking {
    require(mode == "write" || mode == "read")
    val home = File(System.getProperty("user.home"))
    require(File(home, ".graal-smoke").isFile) { "A dedicated smoke home is required" }
    val articles = koin.get<ArticleRepo>()
    val layouts = koin.get<ArticleLayoutRepo>()
    val markdown = "# Graal 中文验证\n\n" + "长文章与 Unicode 验证。\n\n".repeat(400) +
        "\n```kotlin\nfun main() {\n    println(\"中文\")\n}\n```\n"
    val idFile = File(home, "article-id")
    if (mode == "write") {
        val created = articles.create("Graal 中文持久化验证")
        articles.save(created.copy(markdown = markdown))
        idFile.writeText(created.id, Charsets.UTF_8)
        layouts.save(ArticleLayoutMode.SPLIT)
    }
    val id = idFile.readText(Charsets.UTF_8)
    val article = checkNotNull(articles.load(id))
    check(article.markdown == markdown) { "Article text changed" }
    check(articles.list().any { it.id == id })
    check(layouts.load() == ArticleLayoutMode.SPLIT)
    println("PERSISTENCE_OK mode=$mode chars=${markdown.length}")
    if (mode == "write") {
        val exporter = koin.get<WechatArticleRepo>()
        check(exporter.preview(markdown, article.codeTheme).blocks.isNotEmpty())
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        val original = clipboard.getContents(null)
        try {
            check(exporter.copyAsHtml(markdown, article.codeTheme, article.markdownTheme))
            val flavor = DataFlavor("text/html;class=java.lang.String")
            val contents = checkNotNull(clipboard.getContents(null))
            check(contents.isDataFlavorSupported(flavor))
            val html = contents.getTransferData(flavor) as String
            check(html.contains("中文"))
            check(html.contains("&nbsp;"))
            check(html.contains("<br/>"))
            println("PREVIEW_AND_LOCAL_HTML_CLIPBOARD_OK bytes=${html.toByteArray(Charsets.UTF_8).size}")
        } finally {
            clipboard.setContents(original ?: StringSelection(""), null)
        }
    }
}
