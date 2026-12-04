package com.rocybyte.weisome.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.dp
import com.rocybyte.weisome.ui.WeiSomeColors
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class WeiSomeButtonTest {
    /** Checks actual rendered action, selection, hover, and disabled states and their click contracts. */
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun `actions and persistent choices have distinct surfaces`() {
        var actions = 0
        var selections = 0
        val scene = ImageComposeScene(width = 160, height = 300) {
            Column(Modifier.background(Color.White)) {
                WeiSomePrimaryButton("Confirm", { actions++ }, Modifier.width(100.dp))
                WeiSomeSecondaryButton("Cancel", {}, Modifier.width(100.dp))
                WeiSomeRadioIconButton({}, ColorPainter(Color.Transparent), "Selected", selected = true)
                WeiSomePrimaryIconButton({ actions++ }, ColorPainter(Color.Transparent), "Create")
                WeiSomePrimaryButton("Delete", {}, Modifier.width(100.dp), destructive = true)
                WeiSomePrimaryButton("Disabled", { actions++ }, Modifier.width(100.dp), enabled = false)
                WeiSomeRadioIconButton({ selections++ }, ColorPainter(Color.Transparent), "Other", selected = false)
            }
        }
        try {
            scene.render().use { image ->
                Bitmap.makeFromImage(image).use { bitmap ->
                    assertEquals(WeiSomeColors.primary.toArgb(), bitmap.getColor(10, 10))
                    assertEquals(Color.White.toArgb(), bitmap.getColor(10, 50))
                    assertEquals(WeiSomeColors.primaryFixed.toArgb(), bitmap.getColor(10, 90))
                    assertEquals(WeiSomeColors.primary.toArgb(), bitmap.getColor(10, 130))
                    assertEquals(WeiSomeColors.error.toArgb(), bitmap.getColor(10, 170))
                    assertNotEquals(bitmap.getColor(10, 10), bitmap.getColor(10, 210))
                    assertEquals(Color.White.toArgb(), bitmap.getColor(10, 250))
                }
            }
            scene.sendPointerEvent(PointerEventType.Move, Offset(10f, 10f))
            scene.render().use { image ->
                Bitmap.makeFromImage(image).use { bitmap ->
                    assertEquals(lerp(WeiSomeColors.primary, Color.Black, 0.08f).toArgb(), bitmap.getColor(10, 10))
                }
            }
            for (y in listOf(10f, 130f, 210f, 250f)) {
                scene.sendPointerEvent(PointerEventType.Press, Offset(10f, y))
                scene.sendPointerEvent(PointerEventType.Release, Offset(10f, y))
            }
            assertEquals(2, actions)
            assertEquals(1, selections)
        } finally {
            scene.close()
        }
    }
}
