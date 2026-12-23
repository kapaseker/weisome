@file:OptIn(kotlin.time.ExperimentalTime::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.rocybyte.weisome.page.article.screen

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.rocybyte.weisome.article.Article
import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.generated.resources.app_name
import com.rocybyte.weisome.generated.resources.article_create
import com.rocybyte.weisome.generated.resources.article_created_at
import com.rocybyte.weisome.generated.resources.article_delete
import com.rocybyte.weisome.generated.resources.article_empty_hint
import com.rocybyte.weisome.generated.resources.article_group_date_with_year
import com.rocybyte.weisome.generated.resources.article_group_date_without_year
import com.rocybyte.weisome.generated.resources.article_group_recent
import com.rocybyte.weisome.generated.resources.article_group_yesterday
import com.rocybyte.weisome.generated.resources.article_title_label
import com.rocybyte.weisome.generated.resources.article_title_placeholder
import com.rocybyte.weisome.generated.resources.article_updated_at
import com.rocybyte.weisome.generated.resources.ic_add
import com.rocybyte.weisome.generated.resources.ic_delete
import com.rocybyte.weisome.generated.resources.ic_settings
import com.rocybyte.weisome.generated.resources.settings
import com.rocybyte.weisome.page.article.ArticleDateGroupHeading
import com.rocybyte.weisome.page.article.biz.ArticleHomeUiState
import com.rocybyte.weisome.page.article.formatTimestamp
import com.rocybyte.weisome.page.article.groupArticlesByDate
import com.rocybyte.weisome.page.article.localDateOf
import com.rocybyte.weisome.page.article.widget.ArticleDeleteDialog
import com.rocybyte.weisome.page.article.widget.ArticleTitleDialog
import com.rocybyte.weisome.ui.WeiSomeBorders
import com.rocybyte.weisome.ui.WeiSomeColors
import com.rocybyte.weisome.ui.WeiSomeSizes
import com.rocybyte.weisome.ui.WeiSomeSpacing
import com.rocybyte.weisome.ui.WeiSomeTypography
import com.rocybyte.weisome.widget.WeiSomePrimaryIconButton
import com.rocybyte.weisome.widget.MediumIconButton
import com.rocybyte.weisome.widget.WeiSomeCircularProgressIndicator
import com.rocybyte.weisome.widget.WeiSomeText
import com.rocybyte.weisome.widget.weiSomeControlSurface
import kotlin.time.Clock
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Renders the article home screen: loading, empty, and list states with create/delete dialogs. */
@Composable
internal fun ArticleHomeScreen(
    state: ArticleHomeUiState,
    onCreateConfirm: (String) -> Unit,
    onDeleteArticle: (String) -> Unit,
    onOpenArticle: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Article?>(null) }
    val groups = remember(state.articles) {
        groupArticlesByDate(state.articles, localDateOf(Clock.System.now().toEpochMilliseconds()))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(start = WeiSomeSpacing.gutter, end = WeiSomeSpacing.gutter, bottom = WeiSomeSpacing.gutter),
            verticalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackSmall),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WeiSomeText(
                    text = stringResource(Res.string.app_name),
                    style = WeiSomeTypography.h3,
                    modifier = Modifier.weight(1f),
                )
                MediumIconButton(
                    onClick = onOpenSettings,
                    painter = painterResource(Res.drawable.ic_settings),
                    contentDescription = stringResource(Res.string.settings),
                )
            }
            Box(Modifier.fillMaxWidth().height(WeiSomeBorders.thin).background(WeiSomeColors.surfaceContainerHigh))
            when {
                !state.isLoaded -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    WeiSomeCircularProgressIndicator()
                }

                state.articles.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    WeiSomeText(
                        text = stringResource(Res.string.article_empty_hint),
                        style = WeiSomeTypography.bodyLarge,
                        color = WeiSomeColors.onSurfaceVariant,
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = WeiSomeSizes.controlHeight + WeiSomeSpacing.stackSmall),
                ) {
                    groups.forEachIndexed { groupIndex, group ->
                        stickyHeader(key = group.key) {
                            ArticleGroupHeader(heading = group.heading)
                        }
                        itemsIndexed(group.articles, key = { _, article -> article.id }) { index, article ->
                            Column {
                                ArticleCard(
                                    article = article,
                                    onOpenArticle = onOpenArticle,
                                    onDeleteRequest = { pendingDelete = article },
                                )
                                if (index < group.articles.lastIndex) {
                                    Box(
                                        Modifier.fillMaxWidth()
                                            .padding(vertical = WeiSomeSpacing.stackExtraSmall / 2)
                                            .height(WeiSomeBorders.thin)
                                            .background(WeiSomeColors.surfaceContainerHigh),
                                    )
                                }
                            }
                        }
                        if (groupIndex < groups.lastIndex) {
                            item(key = "${group.key}-gap") {
                                Spacer(Modifier.height(WeiSomeSpacing.stackMedium))
                            }
                        }
                    }
                }
            }
        }
        if (state.isLoaded) {
            WeiSomePrimaryIconButton(
                painter = painterResource(Res.drawable.ic_add),
                contentDescription = stringResource(Res.string.article_create),
                onClick = { showCreateDialog = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(WeiSomeSpacing.gutter),
            )
        }
    }

    if (showCreateDialog) {
        ArticleTitleDialog(
            title = stringResource(Res.string.article_title_label),
            initialValue = "",
            placeholder = stringResource(Res.string.article_title_placeholder),
            onConfirm = { title ->
                showCreateDialog = false
                onCreateConfirm(title)
            },
            onDismiss = { showCreateDialog = false },
        )
    }
    pendingDelete?.let { article ->
        ArticleDeleteDialog(
            title = article.title,
            onConfirm = {
                pendingDelete = null
                onDeleteArticle(article.id)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

/** 渲染吸顶分组标题:使用页面背景遮住滚动内容,并在标题下方保留 1dp 分隔线。 */
@Composable
private fun ArticleGroupHeader(heading: ArticleDateGroupHeading) {
    Column(modifier = Modifier.fillMaxWidth().background(WeiSomeColors.background)) {
        WeiSomeText(
            text = articleGroupTitle(heading),
            style = WeiSomeTypography.labelSmall,
            color = WeiSomeColors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = WeiSomeSpacing.stackExtraSmall),
        )
        Box(
            Modifier.fillMaxWidth()
                .height(WeiSomeBorders.thin)
                .background(WeiSomeColors.surfaceContainerHigh),
        )
    }
}

/** 将分组标题语义解析为本地化文案:今年日期不显示年份,非今年显示年份。 */
@Composable
private fun articleGroupTitle(heading: ArticleDateGroupHeading): String = when (heading) {
    ArticleDateGroupHeading.Recent -> stringResource(Res.string.article_group_recent)
    ArticleDateGroupHeading.Yesterday -> stringResource(Res.string.article_group_yesterday)
    is ArticleDateGroupHeading.Date -> if (heading.includeYear) {
        stringResource(Res.string.article_group_date_with_year, heading.year, heading.month, heading.day)
    } else {
        stringResource(Res.string.article_group_date_without_year, heading.month, heading.day)
    }
}

/** Opens an article row and reveals its delete action on hover. */
@Composable
private fun ArticleCard(
    article: Article,
    onOpenArticle: (String) -> Unit,
    onDeleteRequest: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weiSomeControlSurface(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = { onOpenArticle(article.id) },
            )
            .padding(horizontal = WeiSomeSpacing.stackSmall, vertical = WeiSomeSpacing.unit),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackExtraSmall),
        ) {
            WeiSomeText(text = article.title, style = WeiSomeTypography.h3)
            Row(horizontalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackMedium)) {
                WeiSomeText(
                    text = stringResource(Res.string.article_created_at, formatTimestamp(article.createdAt)),
                    style = WeiSomeTypography.labelSmall,
                    color = WeiSomeColors.onSurfaceVariant,
                )
                WeiSomeText(
                    text = stringResource(Res.string.article_updated_at, formatTimestamp(article.updatedAt)),
                    style = WeiSomeTypography.labelSmall,
                    color = WeiSomeColors.onSurfaceVariant,
                )
            }
        }
        if (hovered) {
            MediumIconButton(
                onClick = onDeleteRequest,
                painter = painterResource(Res.drawable.ic_delete),
                contentDescription = stringResource(Res.string.article_delete),
            )
        } else {
            // 占位保持标题与删除按钮区域等宽,避免 hover 时布局跳动。
            Spacer(Modifier.size(WeiSomeSizes.controlHeight))
        }
    }
}
