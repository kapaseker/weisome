package com.rocybyte.weisome.page.article

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.net.URI
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image

/** Formats epoch milliseconds in the system zone as yyyy-MM-dd HH:mm. */
internal actual fun formatTimestamp(epochMillis: Long): String =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(epochMillis))

/** 将时间戳按系统时区转换为日历日期,供首页按自然日分组使用。 */
internal actual fun localDateOf(epochMillis: Long): ArticleLocalDate {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return ArticleLocalDate(date.year, date.monthValue, date.dayOfMonth, date.toEpochDay())
}

/** Fetches and decodes an image off the desktop UI thread. */
internal actual suspend fun loadNetworkImage(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bytes = URI(url).toURL().openStream().use { it.readBytes() }
        Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull()
}
