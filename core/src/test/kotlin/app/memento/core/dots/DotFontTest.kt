package app.memento.core.dots

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DotFontTest {

    @Test
    fun everyGlyphIsSevenRowsOfEqualWidth() {
        val chars = "0123456789%.,:-/ ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        for (c in chars) {
            val g = DotFont.glyph(c)
            assertEquals(DotFont.ROWS, g.size, "rows of '$c'")
            assertTrue(g.all { it.length == g[0].length }, "ragged glyph '$c'")
            assertTrue(g.all { row -> row.all { it == '#' || it == '.' } }, "bad cell in '$c'")
        }
    }

    @Test
    fun layoutAddsTrackingBetweenGlyphsOnly() {
        // 3 (5) + 1 + 4 (5) + 1 + . (1) + 1 + 2 (5) = 19
        assertEquals(19, DotFont.layout("34.2").columns)
        assertEquals(5, DotFont.layout("8").columns)
        assertEquals(0, DotFont.layout("").columns)
    }

    @Test
    fun dotsLandInsideTheLayout() {
        val l = DotFont.layout("MEMENTO 100%")
        assertTrue(l.dots.isNotEmpty())
        assertTrue(l.dots.all { it.column in 0 until l.columns && it.row in 0 until l.rows })
    }

    @Test
    fun lowercaseUsesUppercaseGlyphs() {
        assertEquals(DotFont.layout("MEMENTO"), DotFont.layout("memento"))
    }
}
