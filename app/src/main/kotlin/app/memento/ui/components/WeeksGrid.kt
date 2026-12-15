package app.memento.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.memento.core.life.CellState
import app.memento.core.life.Granularity
import app.memento.core.life.LifeGrid
import app.memento.ui.dots.DOT_FILL
import app.memento.ui.theme.LocalPalette

/**
 * The life grid: one dot per week (or month, or year). Lived cells are solid ink, the current
 * one is the accent with a ring, the rest are faint. One row is one year of age, starting on the
 * birthday, so a row always reads as "the year I was N".
 *
 * Reusable: the home screen draws it full width; any other screen can give it a width and it
 * sizes its own height.
 */
@Composable
fun LifeGridView(
    grid: LifeGrid,
    modifier: Modifier = Modifier,
    description: String,
) {
    val palette = LocalPalette.current
    val perRow = displayColumns(grid.granularity)
    val rows = (grid.totalCells + perRow - 1) / perRow
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val pitch = maxWidth / perRow
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(pitch * rows)
                .semantics { contentDescription = description },
        ) {
            val p = size.width / perRow
            val r = p * DOT_FILL / 2f
            for (i in 0 until grid.totalCells) {
                val cx = (i % perRow) * p + p / 2f
                val cy = (i / perRow) * p + p / 2f
                when (grid.stateOf(i)) {
                    CellState.PAST -> drawCircle(palette.ink, r, Offset(cx, cy))
                    CellState.CURRENT -> {
                        drawCircle(palette.accent, r, Offset(cx, cy))
                        drawCircle(palette.accent, r * 1.9f, Offset(cx, cy), style = Stroke(width = r * 0.35f))
                    }
                    CellState.FUTURE -> drawCircle(palette.futureDot, r, Offset(cx, cy))
                    CellState.OUTSIDE -> Unit
                }
            }
        }
    }
}

/** Cells per drawn row: a year of weeks, two years of months, a decade of years. */
fun displayColumns(g: Granularity): Int = when (g) {
    Granularity.WEEKS -> 52
    Granularity.MONTHS -> 24
    Granularity.YEARS -> 10
}

/** A horizontal dot bar: [total] dots, [filled] solid, the next one in accent. */
@Composable
fun DotProgressBar(
    fraction: Double,
    modifier: Modifier = Modifier,
    total: Int = 40,
) {
    val palette = LocalPalette.current
    val filled = (fraction.coerceIn(0.0, 1.0) * total).toInt().coerceAtMost(total)
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val p = size.width / total
        val r = minOf(p * DOT_FILL / 2f, size.height / 2f)
        for (i in 0 until total) {
            val c = Offset(i * p + p / 2f, size.height / 2f)
            val color = when {
                i < filled -> palette.ink
                i == filled -> palette.accent
                else -> palette.futureDot
            }
            drawCircle(color, r, c)
        }
    }
}

