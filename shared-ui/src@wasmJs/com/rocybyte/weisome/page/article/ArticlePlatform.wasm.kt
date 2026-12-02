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
