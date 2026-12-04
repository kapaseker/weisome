package com.rocybyte.weisome.page.article.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.rocybyte.weisome.article.ArticleLayoutMode
import com.rocybyte.weisome.page.article.biz.ArticleLayoutUiState
import com.rocybyte.weisome.page.article.biz.WechatArticleUiState
import com.rocybyte.weisome.widget.LocalWeiSomeSnackbar
import com.rocybyte.weisome.widget.WeiSomeSnackbarState
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ArticleLayoutTransitionTest {
    /** Checks anchored editor expansion, returning panes, and rapid reversal without moving the toolbar or editing text. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun `panes expand and move independently instead of sliding whole pages`() {
        val mode = mutableStateOf(ArticleLayoutMode.SPLIT)
        val snackbar = WeiSomeSnackbarState()
        var edits = 0
        val scene = ImageComposeScene(width = 1000, height = 400) {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                CompositionLocalProvider(LocalWeiSomeSnackbar provides snackbar) {
                    WechatArticleEditorScreen(
                        state = WechatArticleUiState(title = "Article", markdown = "Source", isArticleLoaded = true),
                        layoutState = ArticleLayoutUiState(isLoaded = true, mode = mode.value),
                        onBack = {},
                        onMarkdownChanged = { edits++ },
                        onTitleChanged = {},
                        onCopyAsHtml = {},
                        onDismissCopyStatus = {},
                        onLayoutModeSelected = { mode.value = it },
                        onCodeThemeSelected = {},
                        onMarkdownThemeSelected = {},
                    )
                }
            }
        }
        /** Captures pane widths, the theme toolbar, and the editor text near its fixed left edge. */
        fun frame(millis: Long): Triple<List<Int>, List<Int>, List<Int>> = scene.render(nanoTime = millis * 1_000_000).use { image ->
            Bitmap.makeFromImage(image).use { bitmap ->
                Triple(
                    (100..900).map { x -> bitmap.getColor(x, 200) },
                    (60..95).flatMap { y -> (800..970).map { x -> bitmap.getColor(x, y) } },
                    (120..155).flatMap { y -> (32..120).map { x -> bitmap.getColor(x, y) } },
                )
            }
        }
        try {
            frame(0)
            val split = frame(16)
            val editorFill = split.first.first()
            mode.value = ArticleLayoutMode.EDITOR_ONLY
            frame(32)
            frame(48)
            val expandingEditor = frame(128)
            val editor = frame(304)
            assertTrue(expandingEditor.first.count { it == editorFill } > split.first.count { it == editorFill })
            assertTrue(expandingEditor.first.count { it == editorFill } < editor.first.count { it == editorFill })
            // The same source text stays at the same left edge while the editor expands.
            assertEquals(split.third, expandingEditor.third)
            assertEquals(split.third, editor.third)
            assertEquals(split.second, expandingEditor.second)

            mode.value = ArticleLayoutMode.SPLIT
            frame(320)
            frame(336)
            val returningPreview = frame(416)
            val splitAgain = frame(592)
            assertTrue(returningPreview.first.count { it == editorFill } > split.first.count { it == editorFill })
            assertTrue(returningPreview.first.count { it == editorFill } < editor.first.count { it == editorFill })
            assertEquals(split.third, returningPreview.third)
            assertEquals(split.first, splitAgain.first)

            mode.value = ArticleLayoutMode.PREVIEW_ONLY
            frame(608)
            frame(624)
            val expandingPreview = frame(704)
            val preview = frame(880)
            assertTrue(expandingPreview.first.count { it == editorFill } < split.first.count { it == editorFill })
            assertNotEquals(split.first, preview.first)
            assertEquals(split.second, expandingPreview.second)
            assertEquals(split.second, preview.second)

            mode.value = ArticleLayoutMode.SPLIT
            frame(896)
            frame(912)
            val returningEditor = frame(992)
            val restoredSplit = frame(1168)
            assertTrue(returningEditor.first.count { it == editorFill } < split.first.count { it == editorFill })
            assertEquals(split.first, restoredSplit.first)
            assertEquals(split.third, restoredSplit.third)

            mode.value = ArticleLayoutMode.EDITOR_ONLY
            frame(1184)
            frame(1232)
            mode.value = ArticleLayoutMode.PREVIEW_ONLY
            frame(1248)
            frame(1296)
            mode.value = ArticleLayoutMode.SPLIT
            frame(1312)
            frame(1408)
            val settled = frame(1600)
            assertEquals(split.first, settled.first)
            assertEquals(split.second, settled.second)
            assertEquals(split.third, settled.third)
            assertEquals(0, edits)
        } finally {
            scene.close()
        }
    }
}
