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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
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
import app.memento.core.story.Band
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
    noted: Set<Int> = emptySet(),
    bands: List<Band> = emptyList(),
    onCellTap: ((Int) -> Unit)? = null,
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
    val geometry = GridGeometry(perRow, rows, decadeRows)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val pitch = (maxWidth - GUTTER) / perRow
        val tap = if (onCellTap == null) Modifier else Modifier.pointerInput(grid, onCellTap) {
            detectTapGestures { at ->
                val gutter = GUTTER.toPx()
                val p = (size.width - gutter) / perRow
                val index = geometry.cellAt(at.x - gutter, at.y, p) ?: return@detectTapGestures
                if (index < grid.totalCells && grid.stateOf(index).let { it == CellState.PAST || it == CellState.CURRENT }) {
                    onCellTap(index)
                }
            }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(pitch * (rows + gaps * DECADE_GAP))
                .then(tap)
                .semantics { contentDescription = description },
        ) {
            val gutter = GUTTER.toPx()
            val p = (size.width - gutter) / perRow
            // A year of weeks packs 52 dots to a row: finer dots keep that field light, not a slab.
            val r = p * (if (perRow >= 52) WEEK_FILL else GRID_FILL) / 2f
            for (row in 0 until rows step decadeRows) {
                val age = row * yearsPerRow
                val y = geometry.rowTop(row, p)
                val text = measurer.measure(age.toString(), labelStyle)
                drawText(text, topLeft = Offset(0f, y + p / 2f - text.size.height / 2f))
            }
            // Chapters sit behind the dots as faint washes, one rounded strip per row they cross.
            for (band in bands) {
                val color = palette.ink.copy(alpha = if (band.tone == 0) BAND_ALPHA else BAND_ALPHA_ALT)
                var i = band.cells.first
                while (i <= band.cells.last) {
                    val row = i / perRow
                    val last = minOf(band.cells.last, row * perRow + perRow - 1)
                    // Rows inside one decade block touch, so a chapter reads as one wash, not stripes.
                    val inset = p * 0.06f
                    val joinsAbove = row % decadeRows != 0 && row * perRow - 1 >= band.cells.first
                    val joinsBelow = (row + 1) % decadeRows != 0 && (row + 1) * perRow <= band.cells.last
                    val top = geometry.rowTop(row, p) + if (joinsAbove) 0f else inset
                    val bottom = geometry.rowTop(row, p) + p - if (joinsBelow) 0f else inset
                    val round = CornerRadius(p * 0.35f)
                    val path = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = gutter + (i % perRow) * p + inset,
                                top = top,
                                right = gutter + (last % perRow + 1) * p - inset,
                                bottom = bottom,
                                topLeftCornerRadius = if (joinsAbove) CornerRadius.Zero else round,
                                topRightCornerRadius = if (joinsAbove) CornerRadius.Zero else round,
                                bottomRightCornerRadius = if (joinsBelow) CornerRadius.Zero else round,
                                bottomLeftCornerRadius = if (joinsBelow) CornerRadius.Zero else round,
                            ),
                        )
                    }
                    drawPath(path, color)
                    i = last + 1
                }
            }
            for (i in 0 until grid.totalCells) {
                val row = i / perRow
                val c = Offset(gutter + (i % perRow) * p + p / 2f, geometry.rowTop(row, p) + p / 2f)
                when (grid.stateOf(i)) {
                    CellState.PAST -> if (i in noted) {
                        // A written week reads as an open ring among solid dots: there, but quiet.
                        drawCircle(palette.ink, p * NOTE_RING, c, style = Stroke(width = p * NOTE_STROKE))
                    } else {
                        drawCircle(palette.ink, r, c)
                    }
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

/** Where rows sit, decade gaps included, and which cell a point falls on. */
private class GridGeometry(val perRow: Int, val rows: Int, val decadeRows: Int) {
    fun rowTop(row: Int, pitch: Float): Float {
        val gapsAbove = if (decadeRows > 1) row / decadeRows else 0
        return (row + gapsAbove * DECADE_GAP) * pitch
    }

    /** The cell under (x, y), x measured from the end of the age gutter. Taps in a gap pick the nearer row. */
    fun cellAt(x: Float, y: Float, pitch: Float): Int? {
        if (x < -pitch / 2f) return null
        val col = (x / pitch).toInt().coerceIn(0, perRow - 1)
        var best = -1
        var bestDistance = Float.MAX_VALUE
        for (row in 0 until rows) {
            val d = kotlin.math.abs(rowTop(row, pitch) + pitch / 2f - y)
            if (d < bestDistance) { bestDistance = d; best = row }
        }
        if (best < 0 || bestDistance > pitch) return null
        return best * perRow + col
    }
}

/** A written week's ring: radius and stroke as shares of the pitch. */
private const val NOTE_RING = 0.27f
private const val NOTE_STROKE = 0.13f

/** Chapter washes, in two tones so neighbours stay apart. */
private const val BAND_ALPHA = 0.06f
private const val BAND_ALPHA_ALT = 0.12f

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

