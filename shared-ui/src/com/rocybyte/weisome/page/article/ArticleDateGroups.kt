package com.rocybyte.weisome.page.article

import com.rocybyte.weisome.article.Article

/** 本地时区下的日历日期,并附带用于比较先后顺序的 epoch 天数。 */
internal data class ArticleLocalDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val epochDay: Long,
)

/** 首页文章分组的标题语义,由 UI 层负责本地化文案。 */
internal sealed interface ArticleDateGroupHeading {
    /** 今天以及晚于今天的修改时间。 */
    data object Recent : ArticleDateGroupHeading

    /** 昨天的修改时间,优先级高于跨年规则。 */
    data object Yesterday : ArticleDateGroupHeading

    /** 更早某个自然日;非今年时需要展示年份。 */
    data class Date(
        val year: Int,
        val month: Int,
        val day: Int,
        val includeYear: Boolean,
    ) : ArticleDateGroupHeading
}

/** 首页列表中的一个分组及其文章,文章保持修改时间降序。 */
internal data class ArticleDateGroup(
    val key: String,
    val heading: ArticleDateGroupHeading,
    val articles: List<Article>,
)

/** 按本地修改日期分组:最近(今天及未来)、昨天、然后更早日期按天倒序。 */
internal fun groupArticlesByDate(
    articles: List<Article>,
    today: ArticleLocalDate,
    dateOf: (Long) -> ArticleLocalDate = ::localDateOf,
): List<ArticleDateGroup> {
    val recent = mutableListOf<Article>()
    val yesterday = mutableListOf<Article>()
    val older = linkedMapOf<Long, MutableList<Article>>()
    val olderDates = mutableMapOf<Long, ArticleLocalDate>()
    articles.sortedByDescending(Article::updatedAt).forEach { article ->
        val date = dateOf(article.updatedAt)
        when {
            date.epochDay >= today.epochDay -> recent += article
            date.epochDay == today.epochDay - 1 -> yesterday += article
            else -> {
                older.getOrPut(date.epochDay) { mutableListOf() } += article
                olderDates[date.epochDay] = date
            }
        }
    }
    return buildList {
        if (recent.isNotEmpty()) {
            add(ArticleDateGroup(KEY_RECENT, ArticleDateGroupHeading.Recent, recent))
        }
        if (yesterday.isNotEmpty()) {
            add(ArticleDateGroup(KEY_YESTERDAY, ArticleDateGroupHeading.Yesterday, yesterday))
        }
        older.entries.sortedByDescending { it.key }.forEach { (epochDay, groupArticles) ->
            val date = checkNotNull(olderDates[epochDay])
            add(
                ArticleDateGroup(
                    key = "date-$epochDay",
                    heading = ArticleDateGroupHeading.Date(
                        year = date.year,
                        month = date.month,
                        day = date.day,
                        includeYear = date.year != today.year,
                    ),
                    articles = groupArticles,
                ),
            )
        }
    }
}

private const val KEY_RECENT = "recent"
private const val KEY_YESTERDAY = "yesterday"
