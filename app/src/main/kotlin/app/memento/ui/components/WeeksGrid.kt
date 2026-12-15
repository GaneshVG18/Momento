package app.memento.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import app.memento.core.life.CellState
import app.memento.core.life.Granularity
import app.memento.core.life.LifeGrid
import app.memento.ui.dots.DOT_FILL
import app.memento.ui.theme.LocalMotion
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType

/**
 * The life grid: one dot per week (or month, or year). Lived cells are solid ink, the current
 * one is the accent inside a ring, the rest are faint. One row is one year of age, starting on
 * the birthday, so a row always reads as "the year I was N". A thin gap after every decade, with
 * the age in the margin, turns four thousand dots into ten readable blocks.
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
    val yearsPerRow = perRow / grid.granularity.columns
    val decadeRows = (10 / yearsPerRow).coerceAtLeast(1)
    val gaps = if (decadeRows > 1) (rows - 1) / decadeRows else 0
    val measurer = rememberTextMeasurer()
    val labelStyle = MementoType.label.copy(fontSize = 9.sp, letterSpacing = 0.sp, color = palette.inkFaint)
    val ringAlpha = if (LocalMotion.current) {
        val pulse by rememberInfiniteTransition(label = "now").animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "ring",
        )
        pulse
    } else {
        1f
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val pitch = (maxWidth - GUTTER) / perRow
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(pitch * (rows + gaps * DECADE_GAP))
                .semantics { contentDescription = description },
        ) {
            val gutter = GUTTER.toPx()
            val p = (size.width - gutter) / perRow
            // A year of weeks packs 52 dots to a row: finer dots keep that field light, not a slab.
            val r = p * (if (perRow >= 52) WEEK_FILL else GRID_FILL) / 2f
            for (row in 0 until rows step decadeRows) {
                val age = row * yearsPerRow
                val y = (row + (row / decadeRows) * (if (decadeRows > 1) DECADE_GAP else 0f)) * p
                val text = measurer.measure(age.toString(), labelStyle)
                drawText(text, topLeft = Offset(0f, y + p / 2f - text.size.height / 2f))
            }
            for (i in 0 until grid.totalCells) {
                val row = i / perRow
                val gapsAbove = if (decadeRows > 1) row / decadeRows else 0
                val cx = gutter + (i % perRow) * p + p / 2f
                val cy = (row + gapsAbove * DECADE_GAP) * p + p / 2f
                val c = Offset(cx, cy)
                when (grid.stateOf(i)) {
                    CellState.PAST -> drawCircle(palette.ink, r, c)
                    CellState.CURRENT -> {
                        drawCircle(palette.accent, p * 0.42f, c)
                        drawCircle(palette.accent, p * 1.15f, c, alpha = ringAlpha, style = Stroke(width = p * 0.16f))
                    }
                    CellState.FUTURE -> drawCircle(palette.futureDot, r, c)
                    CellState.OUTSIDE -> Unit
                }
            }
        }
    }
}

/** Room on the left for the age at the start of each decade. */
private val GUTTER = 22.dp

/** The gap between decades, as a share of the dot pitch. */
private const val DECADE_GAP = 0.9f

/** Grid dots are finer than type dots, so the field reads light. */
private const val GRID_FILL = 0.64f
private const val WEEK_FILL = 0.5f
private const val BAR_FILL = 0.74f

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
        val r = minOf(p * BAR_FILL / 2f, size.height / 2f)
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

