package com.example.mobilemathstudio.ui.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * An empty input box must publish a baseline inside the box. A missing line
 * is treated as the top of the row, so the caret stays in the superscript
 * band beside a power (or the numerator band beside a fraction) until the
 * next character replaces the box with real text.
 */
class SlotCaretMetricsTest {

    @Test
    fun emptySlotBaselineSitsInsideTheBoxNotOnItsTopEdge() {
        assertEquals(0, emptySlotBaselinePx(0))
        assertEquals(0, emptySlotBaselinePx(-4))

        val line = emptySlotBaselinePx(100)
        assertTrue(line in 1..100)
        assertTrue("baseline must not be the top edge", line > 50)
        assertEquals(86, line)
    }
}
