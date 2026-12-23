@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class, org.jetbrains.compose.resources.ExperimentalResourceApi::class)

package com.rocybyte.weisome.page.article

import androidx.compose.ui.graphics.ImageBitmap
import kotlin.io.encoding.Base64
import kotlin.js.JsString
import kotlin.js.Promise
import kotlin.js.js
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import org.jetbrains.compose.resources.decodeToImageBitmap

/** Formats epoch milliseconds in the browser's time zone as yyyy-MM-dd HH:mm. */
internal actual fun formatTimestamp(epochMillis: Long): String = formatBrowserTimestamp(epochMillis.toDouble())

/** 将时间戳按浏览器本地时区转换为日历日期,供首页按自然日分组使用。 */
internal actual fun localDateOf(epochMillis: Long): ArticleLocalDate {
    val parts = browserLocalDateParts(epochMillis.toDouble()).toString().split(",")
    return ArticleLocalDate(parts[0].toInt(), parts[1].toInt(), parts[2].toInt(), parts[3].toLong())
}

/** 返回本地年、月、日与 UTC epoch 天数,以逗号拼接便于 Kotlin 侧解析。 */
private fun browserLocalDateParts(epochMillis: Double): JsString = js("""
    {
        const date = new Date(epochMillis);
        const year = date.getFullYear();
        const month = date.getMonth();
        const day = date.getDate();
        const epochDay = Math.floor(Date.UTC(year, month, day) / 86400000);
        return [year, month + 1, day, epochDay].join(",");
    }
""")

/** Fetches CORS-enabled or same-origin images through the browser. */
internal actual suspend fun loadNetworkImage(url: String): ImageBitmap? =
    try {
        val encoded = fetchImageData(url).await().toString()
        Base64.decode(encoded.substringAfter(',')).decodeToImageBitmap()
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }

/** Formats a JavaScript date with zero-padded local date and time components. */
private fun formatBrowserTimestamp(epochMillis: Double): String = js("""
    {
        const date = new Date(epochMillis);
        const pad = value => String(value).padStart(2, "0");
        return date.getFullYear() + "-" + pad(date.getMonth() + 1) + "-" + pad(date.getDate())
            + " " + pad(date.getHours()) + ":" + pad(date.getMinutes());
    }
""")

/** Reads the response body into a Base64 data URL for bitmap decoding in Kotlin. */
private fun fetchImageData(url: String): Promise<JsString> = js("""
    fetch(url).then(response => {
        if (!response.ok) throw new Error("Image request failed");
        return response.blob();
    }).then(blob => new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.onerror = () => reject(reader.error);
        reader.readAsDataURL(blob);
    }))
""")
