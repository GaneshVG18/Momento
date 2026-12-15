package app.memento.core.life

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GridFitTest {

    @Test
    fun tallBoxKeepsOneYearPerRow() {
        val fit = GridFit.best(totalCells = 80 * 52, baseColumns = 52, width = 360f, height = 800f)
        assertEquals(52, fit.columns)
        assertEquals(80, fit.rows)
    }

    @Test
    fun wideBoxFoldsYearsTogether() {
        val fit = GridFit.best(totalCells = 80 * 52, baseColumns = 52, width = 330f, height = 200f)
        assertTrue(fit.columns > 52)
        assertTrue(fit.columns * fit.rows >= 80 * 52)
        assertTrue(fit.columns * fit.pitch <= 330f + 0.01f && fit.rows * fit.pitch <= 200f + 0.01f)
    }

    @Test
    fun partialLastRowIsCounted() {
        val fit = GridFit.best(totalCells = 53, baseColumns = 52, width = 520f, height = 1000f, maxFold = 1)
        assertEquals(2, fit.rows)
    }
}
