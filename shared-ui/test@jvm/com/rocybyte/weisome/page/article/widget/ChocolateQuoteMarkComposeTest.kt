@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.rocybyte.weisome.page.article.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.CodeThemes
import com.rocybyte.weisome.article.MarkdownBlock
import com.rocybyte.weisome.article.MarkdownInline
import com.rocybyte.weisome.article.MarkdownThemeId
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertTrue

class ChocolateQuoteMarkComposeTest {
    @Test
    /** Verifies the Chocolate preview draws its bitmap quote marks in both card corners. */
    fun `draws bitmap quote marks in both quote corners`() {
        val quote = MarkdownBlock.BlockQuote(
            listOf(MarkdownBlock.Paragraph(listOf(listOf(MarkdownInline.Text("great man oh man"))))),
        )
        val scene = ImageComposeScene(240, 160) {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                CompositionLocalProvider(
                    LocalMarkdownPreviewStyles provides previewStylesFor(MarkdownThemeId.CHOCOLATE),
                    LocalCodeTheme provides CodeThemes.forId(CodeThemeId.GITHUB_LIGHT),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        RenderBlocks(listOf(quote))
                    }
                }
            }
        }
        try {
            var cardTop = Int.MAX_VALUE
            var cardBottom = Int.MIN_VALUE
            var cardLeft = Int.MAX_VALUE
            var cardRight = Int.MIN_VALUE
            val marks = mutableListOf<Pair<Int, Int>>()
            scene.render().use { image ->
                Bitmap.makeFromImage(image).use { bitmap ->
                    for (y in 0 until 160) for (x in 0 until 240) {
                        val color = bitmap.getColor(x, y)
                        val r = (color shr 16) and 0xFF
                        val g = (color shr 8) and 0xFF
                        val b = color and 0xFF
                        if (r > 180 && g > 140 && b < 170) {
                            cardTop = minOf(cardTop, y)
                            cardBottom = maxOf(cardBottom, y)
                            cardLeft = minOf(cardLeft, x)
                            cardRight = maxOf(cardRight, x)
                        }
                        if (r in 180..225 && g in 115..165 && b < 60) {
                            marks += x to y
                        }
                    }
                }
            }
            assertTrue(cardLeft < 5, "the card should start at the container's left edge, got $cardLeft")
            assertTrue(cardRight > 234, "the card should span the full width like a CSS block, got $cardRight")
            val middle = (cardTop + cardBottom) / 2
            val topMarks = marks.filter { it.second < middle }
            val bottomMarks = marks.filter { it.second >= middle }
            assertTrue(topMarks.isNotEmpty(), "expected an opening quote mark above the card midpoint")
            assertTrue(bottomMarks.isNotEmpty(), "expected a closing quote mark below the card midpoint")
            assertTrue(topMarks.minOf { it.first } < 40, "opening mark should sit near the card's left edge")
            assertTrue(bottomMarks.maxOf { it.first } > 150, "closing mark should sit near the card's right edge")
        } finally {
            scene.close()
        }
    }
}
