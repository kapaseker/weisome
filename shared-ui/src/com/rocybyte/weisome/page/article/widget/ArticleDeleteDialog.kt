package com.rocybyte.weisome.page.article.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import com.rocybyte.weisome.generated.resources.*
import com.rocybyte.weisome.ui.*
import com.rocybyte.weisome.widget.WeiSomePrimaryButton
import com.rocybyte.weisome.widget.WeiSomeSecondaryButton
import com.rocybyte.weisome.widget.WeiSomeText
import org.jetbrains.compose.resources.stringResource

/**
 * 删除文章的二次确认弹窗,外壳与 [ArticleTitleDialog] 一致(DESIGN.md Modals 规格)。
 *
 * @param title 待删除文章的标题,用于提示文案。
 * @param onConfirm 用户确认删除时回调。
 * @param onDismiss 取消或点击弹窗外关闭时回调。
 */
@Composable
internal fun ArticleDeleteDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(WeiSomeShapes.medium)
                .background(WeiSomeColors.surfaceContainerLowest)
                .border(WeiSomeBorders.thin, WeiSomeColors.outlineVariant, WeiSomeShapes.medium)
                .padding(WeiSomeSpacing.stackMedium),
            verticalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackSmall),
        ) {
            WeiSomeText(text = stringResource(Res.string.article_delete_hint, title), style = WeiSomeTypography.h3)
            WeiSomeText(
                text = stringResource(Res.string.article_delete_irreversible),
                style = WeiSomeTypography.bodyMedium,
                color = WeiSomeColors.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(WeiSomeSpacing.stackSmall)) {
                Spacer(Modifier.weight(1f))
                WeiSomeSecondaryButton(text = stringResource(Res.string.dialog_cancel), onClick = onDismiss)
                WeiSomePrimaryButton(
                    text = stringResource(Res.string.dialog_confirm),
                    onClick = onConfirm,
                    destructive = true,
                )
            }
        }
    }
}
