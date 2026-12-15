package app.memento.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import app.memento.core.dots.DotFont
import app.memento.core.life.CellState
import app.memento.core.life.LifeGrid
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Widgets can't use custom fonts or draw on a canvas, so MEMENTO draws its dot-matrix parts
 * into small white bitmaps and lets the widget tint them. Tinting at display time (rather than
 * baking colours in) is what lets one bitmap follow light and dark mode on its own.
 *
 * Every bitmap is white with alpha: full alpha for "ink", low alpha for "faint".
 */
object DotBitmaps {

    private const val FILL = 0.74f
    private const val HERO_FILL = 0.86f

    /** Keeps each bitmap well under the widget size limits on any phone. */
    private const val MAX_PIXELS = 900_000

    const val FAINT_ALPHA = 44

    /** The decimal of the hero figure. */
    const val DIM_ALPHA = 140

    /** Unlit cells around the hero figure. */
    const val GHOST_ALPHA = 18

    /** Grid dots are a little finer than type dots, so thousands of them read as a field. */
    private const val GRID_FILL = 0.62f

    fun text(text: String, pitchPx: Float): Bitmap {
        val layout = DotFont.layout(text)
        val p = max(pitchPx, 1f)
        val bmp = Bitmap.createBitmap(
            max(1, (layout.columns * p).toInt()),
            max(1, (layout.rows * p).toInt()),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bmp)
        val paint = whitePaint(255)
        val r = p * FILL / 2f
        for (d in layout.dots) canvas.drawCircle(d.column * p + p / 2f, d.row * p + p / 2f, r, paint)
        return bmp
    }

    /** A single filled dot, [sizePx] across. */
    fun dot(sizePx: Int): Bitmap {
        val n = sizePx.coerceAtLeast(2)
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawCircle(n / 2f, n / 2f, n / 2f, whitePaint(255))
        return bmp
    }

    /**
     * The hero figure, lit like a display panel: [text] at full strength up to [dimFrom]
     * characters, the rest (the decimal) at [DIM_ALPHA], and every unlit cell as a small
     * [GHOST_ALPHA] dot so the figure sits on a visible matrix.
     */
    fun hero(text: String, dimFrom: Int, pitchPx: Float): Bitmap {
        val layout = DotFont.layout(text)
        val split = if (dimFrom in 1 until text.length) DotFont.layout(text.substring(0, dimFrom)).columns else Int.MAX_VALUE
        val p = max(pitchPx, 1f)
        val bmp = Bitmap.createBitmap(
            max(1, (layout.columns * p).toInt()),
            max(1, (layout.rows * p).toInt()),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bmp)
        val lit = HashSet<Long>()
        // The hero's dots nearly touch, so strokes read as lines, not as a scatter of points.
        val r = p * HERO_FILL / 2f
        val ink = whitePaint(255)
        val dim = whitePaint(DIM_ALPHA)
        for (d in layout.dots) {
            lit += d.column.toLong() shl 8 or d.row.toLong()
            canvas.drawCircle(d.column * p + p / 2f, d.row * p + p / 2f, r, if (d.column >= split) dim else ink)
        }
        val ghost = whitePaint(GHOST_ALPHA)
        for (c in 0 until layout.columns) for (row in 0 until layout.rows) {
            if ((c.toLong() shl 8 or row.toLong()) !in lit) {
                canvas.drawCircle(c * p + p / 2f, row * p + p / 2f, r * 0.30f, ghost)
            }
        }
        return bmp
    }

    /**
     * A life grid laid out by years: each row holds [LifeFit.yearsPerRow] whole years of age,
     * and a thin gap separates every decade, so the grid reads as 0-10, 10-20 and so on
     * instead of as an even texture.
     */
    data class LifeFit(
        val yearsPerRow: Int,
        val columns: Int,
        val rows: Int,
        val decadeRows: Int,
        val pitch: Float,
        /** For a row of more than ten years, a gap after every tenth column. */
        val decadeColumns: Int = 0,
    ) {
        val gaps: Int get() = if (decadeRows in 1 until rows) (rows - 1) / decadeRows else 0
        val columnGaps: Int get() = if (decadeColumns in 1 until columns) (columns - 1) / decadeColumns else 0
    }

    /** Gap between decades, as a share of the dot pitch. */
    const val DECADE_GAP = 0.9f

    fun lifeFit(grid: LifeGrid, widthPx: Float, heightPx: Float): LifeFit {
        val perYear = grid.granularity.columns
        val years = (grid.totalCells + perYear - 1) / perYear
        // Rows hold whole years and decades end on a row, so the grid reads in tens.
        val folds = if (perYear == 1) intArrayOf(10, 20, 40) else intArrayOf(1, 2, 5, 10)
        var best: LifeFit? = null
        for (fold in folds) {
            val cols = perYear * fold
            val rows = (years + fold - 1) / fold
            val decadeRows = if (fold < 10) 10 / fold else 0
            val decadeColumns = if (perYear == 1 && fold > 10) 10 else 0
            val candidate = LifeFit(fold, cols, rows, decadeRows, 0f, decadeColumns)
            val pitch = minOf(
                widthPx / (cols + candidate.columnGaps * DECADE_GAP),
                heightPx / (rows + candidate.gaps * DECADE_GAP),
            )
            if (best == null || pitch > best.pitch + 1e-3f) best = candidate.copy(pitch = pitch)
        }
        return best!!
    }

    /** The grid's dots, plus where the current cell is so the widget can mark it on top. */
    class LifeLayers(val base: Bitmap, val widthPx: Int, val heightPx: Int, val nowX: Float, val nowY: Float, val pitch: Float)

    fun lifeGrid(grid: LifeGrid, widthPx: Int, heightPx: Int): LifeLayers {
        val fit = lifeFit(grid, widthPx.toFloat(), heightPx.toFloat())
        var p = floor(fit.pitch * 4f) / 4f
        val colsSpan = fit.columns + fit.columnGaps * DECADE_GAP
        val rowsSpan = fit.rows + fit.gaps * DECADE_GAP
        val scale = (colsSpan * p * rowsSpan * p).let { if (it > MAX_PIXELS) sqrt(MAX_PIXELS / it) else 1f }
        p *= scale
        val bw = (colsSpan * p).toInt().coerceAtLeast(1)
        val bh = (rowsSpan * p).toInt().coerceAtLeast(1)
        val base = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(base)
        val ink = whitePaint(255)
        val faint = whitePaint(FAINT_ALPHA)
        // Big dots (a year each) can be fuller; thousands of small ones read better finer.
        val r = p * (if (p > 24f) FILL else GRID_FILL) / 2f
        var nowX = -1f
        var nowY = -1f
        val perRow = fit.columns
        for (i in 0 until grid.totalCells) {
            val row = i / perRow
            val col = i % perRow
            val gapsAbove = if (fit.decadeRows > 0) row / fit.decadeRows else 0
            val gapsLeft = if (fit.decadeColumns > 0) col / fit.decadeColumns else 0
            val cx = (col + gapsLeft * DECADE_GAP) * p + p / 2f
            val cy = (row + gapsAbove * DECADE_GAP) * p + p / 2f
            when (grid.stateOf(i)) {
                CellState.PAST -> canvas.drawCircle(cx, cy, r, ink)
                CellState.FUTURE -> canvas.drawCircle(cx, cy, r, faint)
                CellState.CURRENT -> { nowX = cx; nowY = cy }
                CellState.OUTSIDE -> Unit
            }
        }
        return LifeLayers(base, bw, bh, nowX, nowY, p)
    }

    /** The "now" mark: a solid dot inside a thin ring, [sizePx] across. */
    fun nowMark(sizePx: Int, dotPx: Float): Bitmap {
        val n = sizePx.coerceAtLeast(3)
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawCircle(n / 2f, n / 2f, dotPx / 2f, whitePaint(255))
        val ring = whitePaint(255).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, n * 0.07f)
        }
        c.drawCircle(n / 2f, n / 2f, n / 2f - ring.strokeWidth, ring)
        return bmp
    }

    /** Two equal-size layers: the dots, and the accent "now" dot alone. */
    class GridLayers(val base: Bitmap, val now: Bitmap, val widthPx: Int, val heightPx: Int)

    /** A one-row dot bar: [total] dots, [filled] lived. The next dot goes on the "now" layer. */
    fun bar(fraction: Double, total: Int, widthPx: Int, heightPx: Int): GridLayers {
        val p = minOf(widthPx.toFloat() / total, heightPx.toFloat()).coerceAtLeast(1f)
        val bw = (total * p).toInt().coerceAtLeast(1)
        val bh = p.toInt().coerceAtLeast(1)
        val base = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val now = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val filled = (fraction.coerceIn(0.0, 1.0) * total).toInt()
        val r = p * FILL / 2f
        val ink = whitePaint(255)
        val faint = whitePaint(FAINT_ALPHA)
        for (i in 0 until total) {
            val cx = i * p + p / 2f
            when {
                i < filled -> Canvas(base).drawCircle(cx, p / 2f, r, ink)
                i == filled -> Canvas(now).drawCircle(cx, p / 2f, r, ink)
                else -> Canvas(base).drawCircle(cx, p / 2f, r, faint)
            }
        }
        return GridLayers(base, now, bw, bh)
    }

    private fun whitePaint(alpha: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        this.alpha = alpha
        style = Paint.Style.FILL
    }
}
