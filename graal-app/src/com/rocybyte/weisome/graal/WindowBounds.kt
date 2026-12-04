package com.rocybyte.weisome.graal

import com.rocybyte.weisome.window.SavedWindowState
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Toolkit

internal const val MinimumWindowWidth = 1280
internal const val MinimumWindowHeight = 720

/** Fits saved bounds inside the best matching currently available screen work area. */
internal fun SavedWindowState.clampToVisibleScreen(
    workAreas: List<Rectangle>,
    defaultWorkArea: Rectangle?,
): SavedWindowState? {
    val availableAreas = workAreas.filter { area -> area.width > 0 && area.height > 0 }
    if (availableAreas.isEmpty()) return null

    val savedBounds = Rectangle(x, y, width, height)
    val targetArea = availableAreas
        .maxByOrNull { area -> intersectionArea(savedBounds, area) }
        ?.takeIf { area -> intersectionArea(savedBounds, area) > 0L }
        ?: defaultWorkArea?.takeIf { area -> area.width > 0 && area.height > 0 }
        ?: availableAreas.first()

    val clampedWidth = width
        .coerceAtLeast(MinimumWindowWidth)
        .coerceAtMost(targetArea.width.coerceAtLeast(MinimumWindowWidth))
    val clampedHeight = height
        .coerceAtLeast(MinimumWindowHeight)
        .coerceAtMost(targetArea.height.coerceAtLeast(MinimumWindowHeight))
    val minimumX = targetArea.x.toLong()
    val minimumY = targetArea.y.toLong()
    val maximumX = minimumX + (targetArea.width - clampedWidth).coerceAtLeast(0)
    val maximumY = minimumY + (targetArea.height - clampedHeight).coerceAtLeast(0)

    return copy(
        x = x.toLong().coerceIn(minimumX, maximumX).toInt(),
        y = y.toLong().coerceIn(minimumY, maximumY).toInt(),
        width = clampedWidth,
        height = clampedHeight,
    )
}

/** Returns usable work areas for all screens together with the default screen area. */
internal fun currentScreenWorkAreas(): Pair<List<Rectangle>, Rectangle?> = try {
    val environment = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val toolkit = Toolkit.getDefaultToolkit()
    val workAreas = environment.screenDevices.mapNotNull { device ->
        val configuration = device.defaultConfiguration
        val bounds = configuration.bounds
        val insets = toolkit.getScreenInsets(configuration)
        Rectangle(
            bounds.x + insets.left,
            bounds.y + insets.top,
            bounds.width - insets.left - insets.right,
            bounds.height - insets.top - insets.bottom,
        ).takeIf { area -> area.width > 0 && area.height > 0 }
    }
    val defaultBounds = environment.defaultScreenDevice?.defaultConfiguration?.bounds
    val defaultWorkArea = workAreas.firstOrNull { area ->
        defaultBounds != null && area.intersects(defaultBounds)
    }

    workAreas to defaultWorkArea
} catch (_: Exception) {
    emptyList<Rectangle>() to null
}

/** Calculates the overlapping pixel area of two rectangles without integer overflow. */
private fun intersectionArea(first: Rectangle, second: Rectangle): Long {
    val left = maxOf(first.x.toLong(), second.x.toLong())
    val top = maxOf(first.y.toLong(), second.y.toLong())
    val right = minOf(
        first.x.toLong() + first.width,
        second.x.toLong() + second.width,
    )
    val bottom = minOf(
        first.y.toLong() + first.height,
        second.y.toLong() + second.height,
    )

    return (right - left).coerceAtLeast(0L) * (bottom - top).coerceAtLeast(0L)
}
