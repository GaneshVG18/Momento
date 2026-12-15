package app.memento.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.memento.Fixtures
import app.memento.core.life.Granularity
import app.memento.core.life.LifeCalculator
import app.memento.core.life.LifeGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WidgetLogicTest {

    @Test
    fun layoutFollowsSize() {
        assertEquals(WidgetLayout.SMALL, layoutFor(DpSize(150.dp, 150.dp)))
        assertEquals(WidgetLayout.MEDIUM, layoutFor(DpSize(330.dp, 150.dp)))
        assertEquals(WidgetLayout.TALL, layoutFor(DpSize(150.dp, 330.dp)))
        assertEquals(WidgetLayout.LARGE, layoutFor(DpSize(330.dp, 330.dp)))
    }

    @Test
    fun gridBitmapsStayWithinTheBoxAndSizeLimit() {
        val grid = LifeGrid.of(LifeCalculator.snapshot(Fixtures.config, Fixtures.today), Granularity.WEEKS)
        val layers = DotBitmaps.lifeGrid(grid, widthPx = 1000, heightPx = 560)
        assertTrue(layers.widthPx <= 1000 && layers.heightPx <= 560)
        assertTrue(layers.widthPx * layers.heightPx <= 900_000)
        assertTrue("the current week is marked", layers.nowX >= 0f && layers.nowY >= 0f)
    }

    @Test
    fun gridRowsHoldWholeYearsSoDecadesLineUp() {
        val grid = LifeGrid.of(LifeCalculator.snapshot(Fixtures.config, Fixtures.today), Granularity.MONTHS)
        val fit = DotBitmaps.lifeFit(grid, 894f, 280f)
        assertTrue(fit.yearsPerRow in listOf(1, 2, 5, 10))
        assertEquals(fit.yearsPerRow * 12, fit.columns)
        assertEquals(10 / fit.yearsPerRow, fit.decadeRows)
    }

    @Test
    fun tooFineAGridFallsBackToACoarserOne() {
        val s = LifeCalculator.snapshot(Fixtures.config, Fixtures.today)
        // 298 x 93 dp at xxhdpi: weeks would be under a dot of 2.8 dp, months are not.
        assertEquals(Granularity.MONTHS, widgetGranularity(s, Granularity.WEEKS, 894f, 279f, 3f))
        assertEquals(Granularity.WEEKS, widgetGranularity(s, Granularity.WEEKS, 1800f, 1600f, 3f))
    }

    @Test
    fun yearsGridPutsTwentyYearsToARowInAWideShortBox() {
        val grid = LifeGrid.of(LifeCalculator.snapshot(Fixtures.config, Fixtures.today), Granularity.YEARS)
        val fit = DotBitmaps.lifeFit(grid, 894f, 180f)
        assertEquals(20, fit.yearsPerRow)
        assertEquals(1, fit.columnGaps)
    }

    @Test
    fun heroBitmapMatchesTheDotGrid() {
        val bmp = DotBitmaps.hero("34.2", 2, 10f)
        assertEquals(70, bmp.height)
        assertEquals(190, bmp.width)
    }

    @Test
    fun textBitmapHasSevenRowsOfDots() {
        val bmp = DotBitmaps.text("34.2", 10f)
        assertEquals(70, bmp.height)
        assertEquals(190, bmp.width)
    }
}
