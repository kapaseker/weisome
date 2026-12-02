package com.rocybyte.weisome.page.article

import androidx.compose.ui.graphics.ImageBitmap

/** Formats article timestamps in the local time zone. */
internal expect fun formatTimestamp(epochMillis: Long): String

/** Retrieves and decodes an image using the platform's network API. */
internal expect suspend fun loadNetworkImage(url: String): ImageBitmap?
