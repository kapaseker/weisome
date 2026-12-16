package com.rocybyte.weisome.page.article.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownInline
import com.rocybyte.weisome.article.MarkdownThemeId
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class AutoSizedTableTest {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    /** Verifies the rendered table moves horizontally when an unbreakable cell exceeds the viewport. */
    fun `scrolls overflowing smart blue table in compose`() {
        val table = MarkdownBlock.Table(
            header = listOf(listOf(MarkdownInline.Text("Key")), listOf(MarkdownInline.Text("Value"))),
            rows = listOf(listOf(listOf(MarkdownInline.Text("ID")), listOf(MarkdownInline.Text("W".repeat(70))))),
        )
        val scene = ImageComposeScene(width = 180, height = 180) {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                CompositionLocalProvider(LocalMarkdownPreviewStyles provides previewStylesFor(MarkdownThemeId.SMART_BLUE)) {
                    Table(table)
                }
            }
        }
        try {
            val before = scene.render().use { image ->
                Bitmap.makeFromImage(image).use { bitmap -> bitmap.getColor(0, 22) }
            }

            scene.sendPointerEvent(PointerEventType.Scroll, Offset(90f, 44f), scrollDelta = Offset(10f, 0f), timeMillis = 1)
            repeat(20) { frame ->
                scene.render(nanoTime = (frame + 1) * 16_000_000L).close()
            }

            val after = scene.render(nanoTime = 400_000_000L).use { image ->
                Bitmap.makeFromImage(image).use { bitmap -> bitmap.getColor(0, 22) }
            }
            assertNotEquals(before, after)
        } finally {
            scene.close()
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    /** Verifies short Hydrogen cells enforce their minimums, center as a table, and scroll in narrow viewports. */
    fun `centers hydrogen tables and scrolls when minimum widths exceed the viewport`() {
        val table = MarkdownBlock.Table(
            header = listOf(listOf(MarkdownInline.Text("A")), listOf(MarkdownInline.Text("B"))),
            rows = listOf(listOf(listOf(MarkdownInline.Text("a")), listOf(MarkdownInline.Text("b")))),
        )
        val border = 0xFFC6C6C6.toInt()
        val white = 0xFFFFFFFF.toInt()

        /** Renders the same two-column table in a viewport of the requested width. */
        fun scene(width: Int) = ImageComposeScene(width = width, height = 180) {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                CompositionLocalProvider(LocalMarkdownPreviewStyles provides previewStylesFor(MarkdownThemeId.HYDROGEN)) {
                    Table(table)
                }
            }
        }

        val wide = scene(360)
        try {
            wide.render().use { image ->
                Bitmap.makeFromImage(image).use { bitmap ->
                    // Two 120px content minimums with 7px padding on both sides yield a 268px table.
                    assertEquals(white, bitmap.getColor(45, 8))
                    assertEquals(border, bitmap.getColor(46, 8))
                    assertEquals(border, bitmap.getColor(313, 8))
                    assertEquals(white, bitmap.getColor(314, 8))
                }
            }
        } finally {
            wide.close()
        }

        val narrow = scene(230)
        try {
            narrow.render().use { image ->
                Bitmap.makeFromImage(image).use { bitmap -> assertEquals(border, bitmap.getColor(0, 8)) }
            }
            narrow.sendPointerEvent(PointerEventType.Scroll, Offset(100f, 20f), scrollDelta = Offset(10f, 0f), timeMillis = 1)
            repeat(20) { frame ->
                narrow.render(nanoTime = (frame + 1) * 16_000_000L).close()
            }
            narrow.render(nanoTime = 400_000_000L).use { image ->
                Bitmap.makeFromImage(image).use { bitmap -> assertNotEquals(border, bitmap.getColor(0, 8)) }
            }
        } finally {
            narrow.close()
        }
    }

    @Test
    /** Verifies columns keep different preferred widths and do not fill unused space. */
    fun `keeps natural widths when they fit`() {
        assertEquals(listOf(50, 130), fitTableColumns(listOf(40..50, 60..130), available = 250))
    }

    @Test
    /** Verifies flexible columns shrink to the viewport without dropping pixels to rounding. */
    fun `shares available space between flexible columns`() {
        assertEquals(listOf(44, 92), fitTableColumns(listOf(40..50, 60..130), available = 136))
    }

    @Test
    /** Verifies the wrapping widths stay intact when the table must scroll. */
    fun `keeps minimum widths when the table overflows`() {
        assertEquals(listOf(40, 60), fitTableColumns(listOf(40..50, 60..130), available = 75))
    }

    @Test
    /** Verifies fill-width columns spread extra space by content preferred width and reuse wrapping fit. */
    fun `fills available width proportionally to preferred widths`() {
        assertEquals(listOf(69, 181), fillTableColumns(listOf(40..50, 60..130), available = 250))
        assertEquals(listOf(42, 78), fillTableColumns(listOf(40..50, 60..130), available = 120))
        assertEquals(listOf(40, 60), fillTableColumns(listOf(40..50, 60..130), available = 75))
    }
}
