@file:OptIn(kotlin.time.ExperimentalTime::class, kotlin.js.ExperimentalWasmJsInterop::class)

package com.rocybyte.weisome.preview

import com.rocybyte.weisome.article.Article
import com.rocybyte.weisome.article.ArticleLayoutMode
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.MarkdownThemeId
import com.rocybyte.weisome.repository.article.ArticleLayoutRepo
import com.rocybyte.weisome.repository.article.ArticleRepo
import com.rocybyte.weisome.repository.settings.DisplaySettingsRepo
import com.rocybyte.weisome.settings.DisplaySettings
import com.rocybyte.weisome.settings.WindowControlsPosition
import com.rocybyte.weisome.storage.settings.WindowControlsPositionStore
import kotlin.js.js
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal enum class ArticleSample { EMPTY, NORMAL, FORMATTING }

internal class PreviewArticleRepository(private val sampleImageUrl: String) : ArticleRepo {
    private val articles = linkedMapOf<String, Article>()
    private var nextId = 0

    init {
        loadSample(ArticleSample.NORMAL)
    }

    /** Replaces the workspace with fresh sample records and retires existing article IDs. */
    fun loadSample(sample: ArticleSample) {
        articles.clear()
        when (sample) {
            ArticleSample.EMPTY -> Unit
            ArticleSample.NORMAL -> {
                val now = Clock.System.now().toEpochMilliseconds()
                val todayStart = localDayMillis(now, dayOffset = 0, hour = 0, minute = 0)
                // 原有 3 篇文章作为「最近」分组的当天数据。
                addArticle("写作清单", ChecklistMarkdown, updatedAt = now)
                addArticle("欢迎使用 WeiSome", WelcomeMarkdown, updatedAt = maxOf(now - 3_600_000L, todayStart))
                addArticle("Test Theme", themeTestMarkdown(sampleImageUrl), updatedAt = maxOf(now - 7_200_000L, todayStart))
                addDayGroup(now, dayOffset = -1, titles = listOf("公众号排版清单", "Markdown 语法速查", "主题配色笔记"))
                addDayGroup(now, dayOffset = -5, titles = listOf("引用块的排版细节", "代码块高亮方案", "表格样式对比"))
                addDayGroup(now, dayOffset = -45, titles = listOf("写作节奏与复盘", "长文拆分技巧", "标题层级设计"))
                listOf("旧版编辑器测试", "年度选题草稿", "早期风格尝试").forEachIndexed { index, title ->
                    addArticle(
                        title,
                        sampleMarkdown(title),
                        updatedAt = localYearMonthDayMillis(now, yearOffset = -1, month = 6, day = 15, hour = 20 - index * 2, minute = 10 + index * 15),
                    )
                }
            }
            ArticleSample.FORMATTING -> addArticle("Markdown 排版样例", formattingMarkdown(sampleImageUrl))
        }
    }

    /** Lists demonstration articles in order of most recent edits. */
    override suspend fun list(): List<Article> = articles.values.reversed().sortedByDescending(Article::updatedAt)

    /** Finds the current record by ID within the test session. */
    override suspend fun load(id: String): Article? = articles[id]

    /** Creates an untitled-content article using the same initial themes as the desktop repository. */
    override suspend fun create(title: String): Article = addArticle(title, "")

    /** Updates an active article and discards late saves from retired workspaces or deleted records. */
    override suspend fun save(article: Article) {
        if (article.id in articles) articles[article.id] = article
    }

    /** Removes an article from the current test session. */
    override suspend fun delete(id: String) {
        articles.remove(id)
    }

    /** Inserts a fresh article using a session-unique ID and the current time unless a modification time is supplied. */
    private fun addArticle(title: String, markdown: String, updatedAt: Long? = null): Article {
        val timestamp = updatedAt ?: Clock.System.now().toEpochMilliseconds()
        val article = Article(
            id = "preview-${++nextId}",
            title = title,
            markdown = markdown,
            createdAt = timestamp,
            updatedAt = timestamp,
            codeTheme = CodeThemeId.GITHUB_LIGHT,
            markdownTheme = MarkdownThemeId.GITHUB,
        )
        articles[article.id] = article
        return article
    }

    /** 添加某一天分组内的 3 篇演示文章,修改时间分布在当天不同时刻。 */
    private fun addDayGroup(baseMillis: Long, dayOffset: Int, titles: List<String>) {
        titles.forEachIndexed { index, title ->
            addArticle(
                title,
                sampleMarkdown(title),
                updatedAt = localDayMillis(baseMillis, dayOffset, hour = 20 - index * 2, minute = 10 + index * 15),
            )
        }
    }
}

/** 生成演示文章的最小正文内容。 */
private fun sampleMarkdown(title: String): String = """
    # $title

    这是用于预览首页日期分组的演示文章。
""".trimIndent()

/** 返回以 [baseMillis] 所在本地日期偏移 [dayOffset] 天、指定时分的时间戳。 */
private fun localDayMillis(baseMillis: Long, dayOffset: Int, hour: Int, minute: Int): Long =
    browserLocalDayMillis(baseMillis.toDouble(), dayOffset, hour, minute).toLong()

/** 在浏览器本地时区构造按天偏移后的时间戳。 */
private fun browserLocalDayMillis(baseMillis: Double, dayOffset: Int, hour: Int, minute: Int): Double = js("""
    {
        const base = new Date(baseMillis);
        return new Date(
            base.getFullYear(),
            base.getMonth(),
            base.getDate() + dayOffset,
            hour,
            minute,
            0,
            0
        ).getTime();
    }
""")

/** 返回以 [baseMillis] 所在本地年份偏移 [yearOffset] 年、指定月日时分的时间戳。 */
private fun localYearMonthDayMillis(
    baseMillis: Long,
    yearOffset: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
): Long = browserLocalYearMonthDayMillis(baseMillis.toDouble(), yearOffset, month, day, hour, minute).toLong()

/** 在浏览器本地时区构造按年偏移并指定月日时分的时间戳。 */
private fun browserLocalYearMonthDayMillis(
    baseMillis: Double,
    yearOffset: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
): Double = js("""
    {
        const base = new Date(baseMillis);
        return new Date(
            base.getFullYear() + yearOffset,
            month - 1,
            day,
            hour,
            minute,
            0,
            0
        ).getTime();
    }
""")

internal class PreviewArticleLayoutRepository : ArticleLayoutRepo {
    var mode = ArticleLayoutMode.SPLIT

    /** Reads the current session's editor layout. */
    override suspend fun load(): ArticleLayoutMode = mode

    /** Keeps the editor layout for the next article opened in this session. */
    override suspend fun save(mode: ArticleLayoutMode) {
        this.mode = mode
    }
}

internal class PreviewWindowControlsPositionStore(
    initial: WindowControlsPosition = WindowControlsPosition.Right,
) : WindowControlsPositionStore {
    private val positionFlow = MutableStateFlow(initial)

    override val platformDefaultPosition: WindowControlsPosition = initial
    override val windowControlsPosition: Flow<WindowControlsPosition> = positionFlow

    /** Applies the saved position within the preview session only. */
    override suspend fun save(position: WindowControlsPosition) {
        positionFlow.value = position
    }
}

internal class PreviewDisplaySettingsRepository : DisplaySettingsRepo {
    var settings = DisplaySettings()

    /** Returns the active text and interface scaling settings. */
    override suspend fun load(): DisplaySettings = settings

    /** Updates the text scale while retaining the interface scale. */
    override suspend fun saveUserTextScale(scale: Float?) {
        settings = settings.copy(userTextScale = scale)
    }

    /** Updates the interface scale while retaining the text scale. */
    override suspend fun saveUserUiScale(scale: Float?) {
        settings = settings.copy(userUiScale = scale)
    }
}

private val WelcomeMarkdown = """
    # 欢迎使用 WeiSome

    在这里编辑 **Markdown**，右侧会显示实时排版。

    > 试试切换文章主题，再点击复制到公众号。

    - 编辑文字
    - 选择一个主题
    - 检查预览和复制结果
""".trimIndent()

private val ChecklistMarkdown = """
    # 写作清单

    1. 确认文章标题和结构。
    2. 检查链接、引用和代码。
    3. 将排版后的内容粘贴到公众号编辑器。
""".trimIndent()

/** Builds the formatting sample with an image served by this preview. */
private fun formattingMarkdown(imageUrl: String): String = """
    # Markdown 排版样例

    ## 段落与链接

    **加粗**、*斜体*、~~删除线~~、`行内代码` 和 [Kotlin](https://kotlinlang.org/)。

    > 这是一段引用，用来检查不同主题下的样式。

    ![示例图片]($imageUrl)

    ---

    ## 表格

    | 项目 | 状态 | 说明 |
    | :--- | :---: | ---: |
    | Markdown | 完成 | 编辑与即时预览 |
    | 公众号 | 待检查 | 内联样式与富文本剪贴板 |

    ## 代码

    ```kotlin
    fun main() {
        val text = "用于测试长代码行的横向滚动、缩进、空格与复制结果。abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        println(text)
    }
    ```
""".trimIndent()

/** Builds a single article for comparing Markdown themes with the same content. */
private fun themeTestMarkdown(imageUrl: String): String = """
    # Test Theme

    同一篇文章可以用来比较主题的标题层级、正文行距、色彩和区块间距。切换右侧的 Markdown 主题后，观察每一节的变化。

    ## 标题层级

    ### 三级标题
    #### 四级标题
    ##### 五级标题
    ###### 六级标题

    ## 正文与行内样式

    这段正文混合了 **粗体**、*斜体*、~~删除线~~、`inlineCode()` 和 [Kotlin 文档](https://kotlinlang.org/docs/home.html)。中英文混排可以帮助观察字体大小、字重和标点间距。

    这是第二段正文，用来比较段落之间的留白。

    ## 列表与引用

    - 无序列表第一项
      - 嵌套条目包含 **强调文字**
    - 无序列表第二项

    1. 有序列表第一项
    2. 有序列表第二项

    > 这是第一层引用，包含 **粗体** 和 `行内代码`。
    >
    > > 这是第二层引用，用来比较缩进、边框和背景。

    ---

    ## 表格与图片

    | 项目 | 预览状态 | 字数 |
    | :--- | :---: | ---: |
    | 标题与正文 | 已检查 | 128 |
    | 代码与图片 | 待检查 | 1024 |

    ![WeiSome 示例图片]($imageUrl)

    ## 代码块

    ```kotlin
    // 保留缩进并检查语法高亮
    fun preview(theme: String) {
        val message = "Markdown theme: " + theme
        println(message)
    }
    ```

    ```text
    保留原始文本
        保留这一行开头的缩进
    ```
""".trimIndent()
