@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.rocybyte.weisome.page.article.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import com.rocybyte.weisome.article.Article
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.MarkdownThemeId
import com.rocybyte.weisome.page.article.biz.ArticleHomeUiState
import com.rocybyte.weisome.ui.WeiSomeColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ArticleHomeGroupsComposeTest {
    @Test
    /** 验证每个日期分组都渲染标题分隔线,且普通分隔线只出现在同一分组内部。 */
    fun `renders group headers and separators only within each group`() {
        val today = LocalDate.now()
        val articles = listOf(
            article("recent-1", today, 10, 0),
            article("recent-2", today, 9, 0),
            article("recent-3", today, 8, 0),
            article("yesterday-1", today.minusDays(1), 20, 0),
            article("yesterday-2", today.minusDays(1), 19, 0),
            article("yesterday-3", today.minusDays(1), 18, 0),
            article("this-year-1", today.minusDays(5), 12, 0),
            article("this-year-2", today.minusDays(5), 11, 0),
            article("this-year-3", today.minusDays(5), 10, 0),
            article("past-year-1", LocalDate.of(today.year - 1, 6, 15), 12, 0),
            article("past-year-2", LocalDate.of(today.year - 1, 6, 15), 11, 0),
            article("past-year-3", LocalDate.of(today.year - 1, 6, 15), 10, 0),
        )
        val scene = screenScene(width = 480, height = 1400, articles = articles)
        try {
            scene.render().use { image ->
                Bitmap.makeFromImage(image).use { bitmap ->
                    val lines = horizontalSeparatorLines(bitmap, width = 480, height = 1400)
                    // 4 个分组标题各 1 条底部分隔线 + 每组 3 篇文章内部 2 条分隔线 = 12 条。
                    assertEquals(12, lines.size, "unexpected separator lines at $lines")
                }
            }
        } finally {
            scene.close()
        }
    }

    @Test
    /** 验证滚动时当前分组的吸顶标题分隔线固定在列表顶部,不会随文章行滚走。 */
    fun `keeps the group header pinned while articles scroll`() {
        val today = LocalDate.now()
        val articles = listOf(
            article("recent-1", today, 10, 0),
            article("recent-2", today, 9, 0),
            article("recent-3", today, 8, 0),
            article("recent-4", today, 7, 0),
            article("recent-5", today, 6, 0),
            article("recent-6", today, 5, 0),
            article("yesterday-1", today.minusDays(1), 20, 0),
            article("yesterday-2", today.minusDays(1), 19, 0),
            article("yesterday-3", today.minusDays(1), 18, 0),
        )
        val scene = screenScene(width = 480, height = 420, articles = articles)
        try {
            val initialLines = renderLines(scene, width = 480, height = 420)
            val pinnedY = initialLines.first()
            val initialPixels = renderPixels(scene, width = 480, height = 420)

            repeat(6) { index ->
                scene.sendPointerEvent(
                    PointerEventType.Scroll,
                    Offset(240f, 240f),
                    scrollDelta = Offset(0f, 120f),
                    timeMillis = (index + 1).toLong(),
                )
                scene.render(nanoTime = (index + 1) * 16_000_000L).close()
            }

            val scrolledLines = renderLines(scene, width = 480, height = 420)
            val scrolledPixels = renderPixels(scene, width = 480, height = 420)
            assertEquals(pinnedY, scrolledLines.first(), "group header separator should stay pinned")
            assertNotEquals(initialPixels.toList(), scrolledPixels.toList(), "articles should have scrolled")
        } finally {
            scene.close()
        }
    }

    /** 构造带页面背景和给定文章列表的首页场景。 */
    private fun screenScene(width: Int, height: Int, articles: List<Article>) = ImageComposeScene(width, height) {
        Box(Modifier.fillMaxSize().background(WeiSomeColors.background)) {
            ArticleHomeScreen(
                state = ArticleHomeUiState(isLoaded = true, articles = articles),
                onCreateConfirm = {},
                onDeleteArticle = {},
                onOpenArticle = {},
                onOpenSettings = {},
            )
        }
    }

    /** 渲染当前场景并返回列表区域内的横向分隔线所在行。 */
    private fun renderLines(scene: ImageComposeScene, width: Int, height: Int): List<Int> =
        scene.render().use { image ->
            Bitmap.makeFromImage(image).use { bitmap -> horizontalSeparatorLines(bitmap, width, height) }
        }

    /** 渲染当前场景并返回整帧像素快照,用于判断列表内容是否滚动。 */
    private fun renderPixels(scene: ImageComposeScene, width: Int, height: Int): IntArray =
        scene.render().use { image ->
            Bitmap.makeFromImage(image).use { bitmap ->
                IntArray(width * height) { index -> bitmap.getColor(index % width, index / width) }
            }
        }

    /** 扫描列表区域中横贯内容的 1dp 分隔线行号。 */
    private fun horizontalSeparatorLines(bitmap: Bitmap, width: Int, height: Int): List<Int> {
        val separator = WeiSomeColors.surfaceContainerHigh.toArgb()
        val sampleXs = listOf(30, width / 2, width - 30)
        return (70 until height).filter { y -> sampleXs.all { x -> bitmap.getColor(x, y) == separator } }
    }

    /** 构造位于指定本地日期与时刻的文章测试数据。 */
    private fun article(id: String, date: LocalDate, hour: Int, minute: Int): Article {
        val timestamp = LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, minute)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        return Article(
            id = id,
            title = id,
            markdown = "",
            createdAt = timestamp,
            updatedAt = timestamp,
            codeTheme = CodeThemeId.GITHUB_LIGHT,
            markdownTheme = MarkdownThemeId.GITHUB,
        )
    }
}
