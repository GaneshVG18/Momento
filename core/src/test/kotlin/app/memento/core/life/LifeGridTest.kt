package app.memento.core.life

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LifeGridTest {

    private fun d(s: String) = LocalDate.parse(s)
    private fun grid(birth: String, today: String, years: Int = 80, g: Granularity = Granularity.WEEKS, target: String? = null) =
        LifeGrid.of(LifeCalculator.snapshot(LifeConfig(d(birth), years, target?.let(::d)), d(today)), g)

    @Test fun `an 80 year life is 80 rows of 52 weeks`() {
        val g = grid("2000-01-01", "2000-01-01")
        assertEquals(80 * 52, g.totalCells)
        assertEquals(80, g.rows)
        assertEquals(0, g.currentIndex)
        assertEquals(0, g.completedCells)
        assertEquals(CellState.CURRENT, g.stateOf(0))
        assertEquals(CellState.FUTURE, g.stateOf(1))
        assertEquals(CellState.OUTSIDE, g.stateOf(80 * 52))
    }

    @Test fun `each row starts on a birthday`() {
        assertEquals(52, grid("2000-06-10", "2001-06-10").currentIndex)
        // The extra day(s) of a year stay in the last cell of the row
        assertEquals(51, grid("2000-06-10", "2001-06-09").currentIndex)
        assertEquals(51, grid("2000-06-10", "2001-06-03").currentIndex) // day 358 -> week 51
        assertEquals(50, grid("2000-06-10", "2001-06-01").currentIndex) // day 356 -> week 50
    }

    @Test fun `weeks advance every seven days`() {
        assertEquals(0, grid("2000-01-01", "2000-01-07").currentIndex)
        assertEquals(1, grid("2000-01-01", "2000-01-08").currentIndex)
        assertEquals(2 * 52 + 10, grid("2000-01-01", "2002-03-12").currentIndex) // 70 days after 2nd birthday
    }

    @Test fun `past cells are those before today`() {
        val g = grid("1996-12-16", "2026-12-15")
        assertEquals(29 * 52 + 51, g.currentIndex)
        assertEquals(g.currentIndex, g.completedCells)
        assertEquals(CellState.PAST, g.stateOf(g.currentIndex - 1))
    }

    @Test fun `months and years`() {
        val m = grid("2000-01-15", "2010-03-20", g = Granularity.MONTHS)
        assertEquals(80 * 12, m.totalCells)
        assertEquals(10 * 12 + 2, m.currentIndex)
        val y = grid("2000-01-15", "2010-03-20", g = Granularity.YEARS)
        assertEquals(80, y.totalCells)
        assertEquals(10, y.currentIndex)
    }

    @Test fun `custom horizon gives a partial last row`() {
        val g = grid("2000-01-01", "2010-01-01", target = "2050-03-01")
        assertEquals(50 * 52 + 8, g.totalCells) // 59 days into the 51st year -> week 8
        assertEquals(51, g.rows)
    }

    @Test fun `beyond the horizon every cell is past`() {
        val g = grid("1940-01-01", "2026-01-11")
        assertEquals(-1, g.currentIndex)
        assertEquals(g.totalCells, g.completedCells)
        assertEquals(CellState.PAST, g.stateOf(g.totalCells - 1))
    }
}
