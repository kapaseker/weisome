package com.rocybyte.weisome.page.article

import com.rocybyte.weisome.article.Article
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.MarkdownThemeId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArticleDateGroupsTest {
    @Test
    /** 验证最近、昨天和其他日期按顺序分组,其他日期按天倒序且组内按修改时间倒序。 */
    fun `groups recent yesterday and older days in descending order`() {
        val dates = mapOf(
            600L to date(2026, 12, 12, epochDay = 990),
            500L to date(2026, 9, 3, epochDay = 900),
            450L to date(2026, 9, 3, epochDay = 900),
            400L to date(2026, 12, 22, epochDay = 1000),
            300L to date(2026, 12, 22, epochDay = 1000),
            200L to date(2026, 12, 21, epochDay = 999),
        )
        val articles = listOf(
            article("older", 600),
            article("today-early", 300),
            article("yesterday", 200),
            article("today-late", 400),
            article("sep-early", 450),
            article("sep-late", 500),
        )

        val groups = groupArticlesByDate(articles, date(2026, 12, 22, 1000)) { millis -> dates.getValue(millis) }

        assertEquals(listOf("recent", "yesterday", "date-990", "date-900"), groups.map { it.key })
        assertEquals(
            listOf(
                ArticleDateGroupHeading.Recent,
                ArticleDateGroupHeading.Yesterday,
                ArticleDateGroupHeading.Date(2026, 12, 12, includeYear = false),
                ArticleDateGroupHeading.Date(2026, 9, 3, includeYear = false),
            ),
            groups.map { it.heading },
        )
        assertEquals(listOf("today-late", "today-early"), groups[0].articles.map { it.id })
        assertEquals(listOf("yesterday"), groups[1].articles.map { it.id })
        assertEquals(listOf("older"), groups[2].articles.map { it.id })
        assertEquals(listOf("sep-late", "sep-early"), groups[3].articles.map { it.id })
    }

    @Test
    /** 验证晚于今天的修改时间合并进最近分组并排在最前,不产生未来日期分组。 */
    fun `future timestamps fold into recent group`() {
        val dates = mapOf(
            500L to date(2026, 12, 23, epochDay = 1001),
            400L to date(2026, 12, 22, epochDay = 1000),
        )

        val groups = groupArticlesByDate(
            listOf(article("today", 400), article("future", 500)),
            date(2026, 12, 22, 1000),
        ) { millis -> dates.getValue(millis) }

        assertEquals(1, groups.size)
        assertEquals(ArticleDateGroupHeading.Recent, groups.single().heading)
        assertEquals(listOf("future", "today"), groups.single().articles.map { it.id })
    }

    @Test
    /** 验证元旦时去年的 12 月 31 日仍归入昨天,更早的去年日期才显示年份。 */
    fun `yesterday wins across year boundary and older years include year`() {
        val dates = mapOf(
            400L to date(2026, 1, 1, epochDay = 1000),
            300L to date(2025, 12, 31, epochDay = 999),
            200L to date(2025, 12, 30, epochDay = 998),
        )

        val groups = groupArticlesByDate(
            listOf(article("today", 400), article("yesterday", 300), article("older", 200)),
            date(2026, 1, 1, 1000),
        ) { millis -> dates.getValue(millis) }

        assertEquals(
            listOf(
                ArticleDateGroupHeading.Recent,
                ArticleDateGroupHeading.Yesterday,
                ArticleDateGroupHeading.Date(2025, 12, 30, includeYear = true),
            ),
            groups.map { it.heading },
        )
    }

    @Test
    /** 验证今年日期不显示年份,非今年日期显示年份。 */
    fun `marks year visibility by current year`() {
        val dates = mapOf(
            400L to date(2025, 6, 15, epochDay = 900),
            300L to date(2026, 3, 5, epochDay = 950),
        )

        val groups = groupArticlesByDate(
            listOf(article("last-year", 400), article("this-year", 300)),
            date(2026, 12, 22, 1000),
        ) { millis -> dates.getValue(millis) }

        val headings = groups.map { it.heading as ArticleDateGroupHeading.Date }
        assertEquals(listOf(false, true), headings.map { it.includeYear })
        assertEquals(listOf(3 to 5, 6 to 15), headings.map { it.month to it.day })
    }

    @Test
    /** 验证空列表不会产生任何分组。 */
    fun `empty input yields no groups`() {
        assertTrue(groupArticlesByDate(emptyList(), date(2026, 12, 22, 1000)) { error("not called") }.isEmpty())
    }

    /** 构造带默认主题的最小文章测试数据。 */
    private fun article(id: String, updatedAt: Long) = Article(
        id = id,
        title = id,
        markdown = "",
        createdAt = updatedAt,
        updatedAt = updatedAt,
        codeTheme = CodeThemeId.GITHUB_LIGHT,
        markdownTheme = MarkdownThemeId.GITHUB,
    )

    /** 构造仅用于分组断言的本地日期。 */
    private fun date(year: Int, month: Int, day: Int, epochDay: Long) =
        ArticleLocalDate(year, month, day, epochDay)
}
