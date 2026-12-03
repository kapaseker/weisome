package com.rocybyte.weisome.widget

import com.rocybyte.weisome.settings.WindowControlsPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WindowTitleBarOrderTest {
    @Test
    /** Verifies left placement uses the macOS order with close leading. */
    fun `left position keeps close outermost left`() {
        assertEquals(
            listOf(TitleBarControl.Close, TitleBarControl.Minimize, TitleBarControl.Maximize),
            windowControlOrder(WindowControlsPosition.Left),
        )
    }

    @Test
    /** Verifies right placement uses the Windows order with close trailing. */
    fun `right position keeps close outermost right`() {
        val order = windowControlOrder(WindowControlsPosition.Right)

        assertEquals(
            listOf(TitleBarControl.Minimize, TitleBarControl.Maximize, TitleBarControl.Close),
            order,
        )
        assertTrue(order.last() == TitleBarControl.Close)
    }
}
