package com.rocybyte.weisome.nativecheck;

import com.rocybyte.weisome.article.Article;
import com.rocybyte.weisome.article.ArticleLayoutMode;
import com.rocybyte.weisome.di.PlatformDataModule_jvmKt;
import com.rocybyte.weisome.repository.article.ArticleLayoutRepo;
import com.rocybyte.weisome.repository.article.ArticleRepo;
import com.rocybyte.weisome.repository.article.WechatArticleRepo;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import kotlin.Unit;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.JvmClassMappingKt;
import kotlinx.coroutines.BuildersKt;
import org.koin.core.KoinApplication;

/** Test-only native entry; never included in the application JAR or release image. */
public final class NativeRepositorySmoke {
    /** Prevents creation of the test entry class. */
    private NativeRepositorySmoke() {}

    /** Writes or reopens fixture data through production repositories and validates local HTML. */
    public static void main(String[] args) {
        try {
            Path home = Path.of(System.getProperty("user.home"));
            check(Files.isRegularFile(home.resolve(".graal-smoke")), "Dedicated smoke home required");
            check(args.length == 1 && (args[0].equals("write") || args[0].equals("read")), "write/read mode required");
            String mode = args[0];
            var app = KoinApplication.Companion.init().modules(PlatformDataModule_jvmKt.getPlatformDataModule());
            var koin = app.getKoin();
            ArticleRepo articles = koin.get(JvmClassMappingKt.getKotlinClass(ArticleRepo.class), null, null);
            ArticleLayoutRepo layouts = koin.get(JvmClassMappingKt.getKotlinClass(ArticleLayoutRepo.class), null, null);
            String markdown = "# Graal 中文验证\n\n" + "长文章与 Unicode 验证。\n\n".repeat(400)
                + "\n```kotlin\nfun main() {\n    println(\"中文\")\n}\n```\n";
            Path idFile = home.resolve("article-id");
            if (mode.equals("write")) {
                Article created = BuildersKt.runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) -> articles.create("Graal 中文持久化验证", continuation));
                Article saved = new Article(created.getId(), created.getTitle(), markdown, created.getCreatedAt(), created.getUpdatedAt(), created.getCodeTheme(), created.getMarkdownTheme());
                BuildersKt.<Unit>runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) -> articles.save(saved, continuation));
                Files.writeString(idFile, created.getId(), StandardCharsets.UTF_8);
                BuildersKt.<Unit>runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) -> layouts.save(ArticleLayoutMode.SPLIT, continuation));
            }
            String id = Files.readString(idFile, StandardCharsets.UTF_8);
            Article article = BuildersKt.runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) -> articles.load(id, continuation));
            check(article != null && article.getMarkdown().equals(markdown), "Persisted article differs");
            ArticleLayoutMode layout = BuildersKt.runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) -> layouts.load(continuation));
            check(layout == ArticleLayoutMode.SPLIT, "Layout did not persist");
            System.out.println("PERSISTENCE_OK mode=" + mode);
            if (mode.equals("write")) {
                WechatArticleRepo exporter = koin.get(JvmClassMappingKt.getKotlinClass(WechatArticleRepo.class), null, null);
                check(!exporter.preview(markdown, article.getCodeTheme()).getBlocks().isEmpty(), "Empty preview");
                var clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
                var original = clipboard.getContents(null);
                try {
                    boolean copied = BuildersKt.runBlocking(EmptyCoroutineContext.INSTANCE, (scope, continuation) -> exporter.copyAsHtml(markdown, article.getCodeTheme(), article.getMarkdownTheme(), continuation));
                    check(copied, "HTML copy failed");
                    String html = (String) clipboard.getContents(null).getTransferData(new DataFlavor("text/html;class=java.lang.String"));
                    check(html.contains("中文") && html.contains("&nbsp;") && html.contains("<br/>"), "HTML text or whitespace lost");
                    System.out.println("PREVIEW_AND_LOCAL_HTML_CLIPBOARD_OK");
                } finally {
                    clipboard.setContents(original == null ? new StringSelection("") : original, null);
                }
            }
            System.exit(0);
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }

    /** Fails the standalone check independently of JVM assertion flags. */
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
