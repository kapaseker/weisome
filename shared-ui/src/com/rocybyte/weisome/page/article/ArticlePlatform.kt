package com.rocybyte.weisome.page.article

import androidx.compose.ui.graphics.ImageBitmap

/** Formats article timestamps in the local time zone. */
internal expect fun formatTimestamp(epochMillis: Long): String

/** 将时间戳转换为本地时区的日历日期与 epoch 天数。 */
internal expect fun localDateOf(epochMillis: Long): ArticleLocalDate

/** Retrieves and decodes an image using the platform's network API. */
internal expect suspend fun loadNetworkImage(url: String): ImageBitmap?
