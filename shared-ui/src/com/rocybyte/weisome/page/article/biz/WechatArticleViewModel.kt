package com.rocybyte.weisome.page.article.biz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rocybyte.weisome.article.Article
import com.rocybyte.weisome.article.ArticleLayoutMode
import com.rocybyte.weisome.article.CodeThemeId
import com.rocybyte.weisome.article.MarkdownDocument
import com.rocybyte.weisome.article.MarkdownThemeId
import com.rocybyte.weisome.repository.article.ArticleLayoutRepo
import com.rocybyte.weisome.repository.article.ArticleRepo
import com.rocybyte.weisome.repository.article.WechatArticleRepo
import kotlinx.coroutines.CancellationException
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class WechatArticleUiState(
    val title: String = "",
    val markdown: String = "",
    val preview: MarkdownDocument = MarkdownDocument(emptyList()),
    val copySucceeded: Boolean? = null,
    val isArticleLoaded: Boolean = false,
    val codeTheme: CodeThemeId = CodeThemeId.GITHUB_LIGHT,
    val markdownTheme: MarkdownThemeId = MarkdownThemeId.GITHUB,
)

data class ArticleLayoutUiState(
    val isLoaded: Boolean = false,
    val mode: ArticleLayoutMode = ArticleLayoutMode.SPLIT,
)

/** 文章编辑页的 ViewModel:加载草稿、维护标题/正文/预览,并按固定周期自动保存。 */
@OptIn(ExperimentalTime::class)
class WechatArticleViewModel(
    private val repository: WechatArticleRepo,
    private val layoutRepository: ArticleLayoutRepo,
    private val articleRepository: ArticleRepo,
    previewMarkdown: String,
    private val articleId: String,
    private val autoSaveIntervalMillis: Long = 5_000,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        WechatArticleUiState(preview = repository.preview(previewMarkdown, CodeThemeId.GITHUB_LIGHT)),
    )
    val uiState: StateFlow<WechatArticleUiState> = _uiState.asStateFlow()
    private val _layoutState = MutableStateFlow(ArticleLayoutUiState())
    val layoutState: StateFlow<ArticleLayoutUiState> = _layoutState.asStateFlow()
    private var layoutSaveJob: Job? = null
    private var copyJob: Job? = null
    private val draftSaveMutex = Mutex()

    // ponytail: onCleared 里的最终保存是 fire-and-forget,进程若在写库完成前退出,
    // 最多丢最后一个保存周期内的编辑;桌面常驻进程场景可接受。
    private val finalSaveScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lastSavedTitle: String = ""
    private var lastSavedMarkdown: String = ""
    private var lastSavedCodeTheme: CodeThemeId = CodeThemeId.GITHUB_LIGHT
    private var lastSavedMarkdownTheme: MarkdownThemeId = MarkdownThemeId.GITHUB
    private var createdAt: Long = 0

    init {
        viewModelScope.launch {
            val restoredMode = try {
                layoutRepository.load()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                println("Unable to load article layout: ${error.message}")
                null
            }
            _layoutState.value = ArticleLayoutUiState(
                isLoaded = true,
                mode = restoredMode ?: ArticleLayoutMode.SPLIT,
            )
        }
        viewModelScope.launch { loadArticle() }
        viewModelScope.launch {
            while (isActive) {
                delay(autoSaveIntervalMillis)
                saveIfDirty()
            }
        }
    }

    /** Updates the source and preview while clearing the previous copy result. */
    fun onMarkdownChanged(markdown: String) {
        _uiState.update {
            it.copy(
                markdown = markdown,
                preview = repository.preview(markdown, it.codeTheme),
                copySucceeded = null,
            )
        }
    }

    /** Updates the article title; the periodic draft save persists it together with the source. */
    fun onTitleChanged(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    /** Applies a code theme immediately by re-rendering the preview; the periodic save persists it. */
    fun onCodeThemeSelected(theme: CodeThemeId) {
        _uiState.update { state ->
            if (state.codeTheme == theme) state else {
                state.copy(
                    codeTheme = theme,
                    preview = if (state.markdown.isNotBlank()) repository.preview(state.markdown, theme) else state.preview,
                    copySucceeded = null,
                )
            }
        }
    }

    /** Applies a Markdown theme immediately; the presentation-only value needs no preview re-render. */
    fun onMarkdownThemeSelected(theme: MarkdownThemeId) {
        _uiState.update { state ->
            if (state.markdownTheme == theme) state else state.copy(markdownTheme = theme, copySucceeded = null)
        }
    }

    /** Copies the current non-blank article and records whether the operation succeeded. */
    fun copyAsHtml() {
        val state = _uiState.value
        if (state.markdown.isBlank()) return
        copyJob?.cancel()
        copyJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val succeeded = repository.copyAsHtml(state.markdown, state.codeTheme, state.markdownTheme)
            _uiState.update {
                if (it.markdown == state.markdown && it.codeTheme == state.codeTheme && it.markdownTheme == state.markdownTheme) {
                    it.copy(copySucceeded = succeeded)
                } else {
                    it
                }
            }
        }
    }

    /** Clears the transient copy feedback once it has been shown. */
    fun dismissCopyStatus() {
        _uiState.update { it.copy(copySucceeded = null) }
    }

    /** Applies a layout mode immediately and persists the latest selection in the background. */
    fun onLayoutModeSelected(mode: ArticleLayoutMode) {
        if (!_layoutState.value.isLoaded || _layoutState.value.mode == mode) return

        _layoutState.value = ArticleLayoutUiState(isLoaded = true, mode = mode)
        layoutSaveJob?.cancel()
        layoutSaveJob = viewModelScope.launch {
            try {
                layoutRepository.save(mode)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                println("Unable to save article layout: ${error.message}")
            }
        }
    }

    /** Persists pending edits before returning to the article list. */
    suspend fun flushDraft() {
        saveIfDirty()
    }

    /** Attempts a final draft save when navigation disposes the editor. */
    override fun onCleared() {
        finalSaveScope.launch { saveIfDirty() }
    }

    /** 读取指定文章并填充标题、正文与预览;文章缺失时按空文章继续,后续自动保存会重建记录。 */
    private suspend fun loadArticle() {
        val article = try {
            articleRepository.load(articleId)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            println("Unable to load article: ${error.message}")
            null
        }
        if (article == null) {
            createdAt = Clock.System.now().toEpochMilliseconds()
            _uiState.update { it.copy(isArticleLoaded = true) }
            return
        }
        createdAt = article.createdAt
        lastSavedTitle = article.title
        lastSavedMarkdown = article.markdown
        lastSavedCodeTheme = article.codeTheme
        lastSavedMarkdownTheme = article.markdownTheme
        _uiState.update {
            it.copy(
                title = article.title,
                markdown = article.markdown,
                codeTheme = article.codeTheme,
                markdownTheme = article.markdownTheme,
                preview = if (article.markdown.isNotBlank()) repository.preview(article.markdown, article.codeTheme) else it.preview,
                isArticleLoaded = true,
            )
        }
    }

    /** 标题、正文或主题相对上次保存有变化时写入数据库,并刷新已保存基线;失败仅打印,等待下个周期重试。 */
    private suspend fun saveIfDirty() = draftSaveMutex.withLock {
        val state = _uiState.value
        if (!state.isArticleLoaded) return@withLock
        if (state.title == lastSavedTitle && state.markdown == lastSavedMarkdown &&
            state.codeTheme == lastSavedCodeTheme && state.markdownTheme == lastSavedMarkdownTheme
        ) {
            return@withLock
        }
        try {
            articleRepository.save(
                Article(
                    id = articleId,
                    title = state.title,
                    markdown = state.markdown,
                    createdAt = createdAt,
                    updatedAt = Clock.System.now().toEpochMilliseconds(),
                    codeTheme = state.codeTheme,
                    markdownTheme = state.markdownTheme,
                ),
            )
            lastSavedTitle = state.title
            lastSavedMarkdown = state.markdown
            lastSavedCodeTheme = state.codeTheme
            lastSavedMarkdownTheme = state.markdownTheme
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            println("Unable to save article draft: ${error.message}")
        }
    }
}
