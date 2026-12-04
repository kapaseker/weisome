@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, kotlin.js.ExperimentalWasmJsInterop::class, org.jetbrains.compose.resources.ExperimentalResourceApi::class)

package com.rocybyte.weisome.preview

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeViewport
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import com.rocybyte.weisome.article.ArticleLayoutMode
import com.rocybyte.weisome.di.uiModule
import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.preview.resources.Res as PreviewRes
import com.rocybyte.weisome.preview.resources.noto_sans_sc
import com.rocybyte.weisome.repository.article.ArticleLayoutRepo
import com.rocybyte.weisome.repository.article.ArticleRepo
import com.rocybyte.weisome.repository.article.WechatArticleRepo
import com.rocybyte.weisome.repository.article.WechatArticleRepository
import com.rocybyte.weisome.repository.code.CodeHighlightRepo
import com.rocybyte.weisome.repository.code.CodeHighlightRepository
import com.rocybyte.weisome.repository.settings.DisplaySettingsRepo
import com.rocybyte.weisome.settings.DisplaySettings
import com.rocybyte.weisome.storage.settings.WindowControlsPositionStore
import com.rocybyte.weisome.ui.WeiSomeApp
import com.rocybyte.weisome.widget.WindowControls
import com.rocybyte.weisome.ui.WeiSomeAppRoot
import kotlin.js.JsAny
import kotlin.js.Promise
import kotlin.js.js
import kotlinx.browser.document
import kotlinx.coroutines.await
import org.jetbrains.compose.resources.Font
import org.koin.core.context.startKoin
import org.koin.dsl.module
import org.w3c.dom.HTMLSelectElement
import org.w3c.dom.events.Event

/** Mounts the production UI with browser services and in-memory demonstration data. */
fun main() {
    val host = checkNotNull(document.getElementById("app"))
    val articles = PreviewArticleRepository(absoluteUrl(Res.getUri("drawable/ic_app.png")))
    val layout = PreviewArticleLayoutRepository()
    val display = PreviewDisplaySettingsRepository()
    val windowControls = PreviewWindowControlsPositionStore()
    var forceCopyFailure = false
    var workspaceRevision by mutableIntStateOf(0)
    var maximized by mutableStateOf(host.classList.contains("maximized"))
    document.addEventListener("weisome-window-state-changed", {
        maximized = host.classList.contains("maximized")
    })
    val previewWindowControls = WindowControls(
        maximized = { maximized },
        onClose = { document.dispatchEvent(Event("weisome-window-close")) },
        onMinimize = { document.dispatchEvent(Event("weisome-window-minimize")) },
        onToggleMaximized = { document.dispatchEvent(Event("weisome-window-toggle-maximized")) },
    )

    startKoin {
        modules(uiModule, module {
            single<ArticleRepo> { articles }
            single<ArticleLayoutRepo> { layout }
            single<DisplaySettingsRepo> { display }
            single<WindowControlsPositionStore> { windowControls }
            single<CodeHighlightRepo> { CodeHighlightRepository() }
            single<WechatArticleRepo> {
                WechatArticleRepository(get()) { html ->
                    check(!forceCopyFailure)
                    writeBrowserClipboard(html).await()
                }
            }
        })
    }

    val dataset = selector("articles")
    val layoutPreset = selector("layout")
    val textScalePreset = selector("text-scale")
    val uiScalePreset = selector("ui-scale")
    val copyResult = selector("copy-result")

    document.getElementById("apply-articles")?.addEventListener("click", {
        articles.loadSample(ArticleSample.valueOf(dataset.value))
        workspaceRevision++
    })
    layoutPreset.addEventListener("change", {
        layout.mode = ArticleLayoutMode.valueOf(layoutPreset.value)
        workspaceRevision++
    })
    textScalePreset.addEventListener("change", {
        display.settings = display.settings.copy(userTextScale = textScalePreset.value.toFloatOrNull())
        workspaceRevision++
    })
    uiScalePreset.addEventListener("change", {
        display.settings = display.settings.copy(userUiScale = uiScalePreset.value.toFloatOrNull())
        workspaceRevision++
    })
    copyResult.addEventListener("change", { forceCopyFailure = copyResult.value == "failure" })

    ComposeViewport(host) {
        val resolver = LocalFontFamilyResolver.current
        val chineseFallback = FontFamily(Font(PreviewRes.font.noto_sans_sc))
        var fontsReady by remember { mutableStateOf(false) }
        LaunchedEffect(resolver) {
            resolver.preload(chineseFallback)
            fontsReady = true
        }
        if (!fontsReady) return@ComposeViewport

        key(workspaceRevision) {
            WeiSomeAppRoot {
                WeiSomeApp(fontFamily = chineseFallback, windowControls = previewWindowControls)
            }
        }
    }
    document.getElementById("controls")?.removeAttribute("disabled")
}

/** Resolves an HTML selector from the preview controls. */
private fun selector(id: String): HTMLSelectElement = document.getElementById(id) as HTMLSelectElement

/** Writes the exported HTML using a browser ClipboardItem and awaits the real result. */
private fun writeBrowserClipboard(html: String): Promise<JsAny?> = js("""
    (async () => {
        await navigator.clipboard.write([new ClipboardItem({
            "text/html": new Blob([html], {type: "text/html"}),
            "text/plain": new Blob([html], {type: "text/plain"})
        })]);
    })()
""")

/** Resolves a packaged resource URL for use in a Markdown image fixture. */
private fun absoluteUrl(path: String): String = js("new URL(path, document.baseURI).href")
