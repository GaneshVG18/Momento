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
        val layers = DotBitmaps.grid(grid, 52, widthPx = 1000, heightPx = 560)
        assertTrue(layers.widthPx <= 1000 && layers.heightPx <= 560)
        assertEquals(layers.base.width, layers.now.width)
        assertTrue(layers.widthPx * layers.heightPx <= 900_000)
    }

    @Test
    fun textBitmapHasSevenRowsOfDots() {
        val bmp = DotBitmaps.text("34.2", 10f)
        assertEquals(70, bmp.height)
        assertEquals(190, bmp.width)
    }
}
