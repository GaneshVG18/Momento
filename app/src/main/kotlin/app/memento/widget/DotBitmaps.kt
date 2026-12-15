package app.memento.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import app.memento.core.dots.DotFont
import app.memento.core.life.CellState
import app.memento.core.life.GridFit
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

    /** Keeps each bitmap well under the widget size limits on any phone. */
    private const val MAX_PIXELS = 900_000

    const val FAINT_ALPHA = 48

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

    /** Two equal-size layers of a grid: the lived/ahead dots, and the "now" dot alone. */
    class GridLayers(val base: Bitmap, val now: Bitmap, val widthPx: Int, val heightPx: Int)

    /**
     * Draws [grid] folded to fit [widthPx] x [heightPx] with the largest dots that fit.
     * @param baseColumns natural cells per row (52 weeks).
     */
    fun grid(grid: LifeGrid, baseColumns: Int, widthPx: Int, heightPx: Int): GridLayers {
        val fit = GridFit.best(grid.totalCells, baseColumns, widthPx.toFloat(), heightPx.toFloat())
        var p = floor(fit.pitch * 4f) / 4f
        val w = (fit.columns * p).toInt().coerceAtLeast(1)
        val h = (fit.rows * p).toInt().coerceAtLeast(1)
        val scale = if (w * h > MAX_PIXELS) sqrt(MAX_PIXELS.toFloat() / (w * h)) else 1f
        p *= scale
        val bw = (fit.columns * p).toInt().coerceAtLeast(1)
        val bh = (fit.rows * p).toInt().coerceAtLeast(1)
        val base = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val now = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val baseCanvas = Canvas(base)
        val nowCanvas = Canvas(now)
        val ink = whitePaint(255)
        val faint = whitePaint(FAINT_ALPHA)
        val r = p * FILL / 2f
        for (i in 0 until grid.totalCells) {
            val cx = (i % fit.columns) * p + p / 2f
            val cy = (i / fit.columns) * p + p / 2f
            when (grid.stateOf(i)) {
                CellState.PAST -> baseCanvas.drawCircle(cx, cy, r, ink)
                CellState.FUTURE -> baseCanvas.drawCircle(cx, cy, r, faint)
                CellState.CURRENT -> {
                    // Slightly larger so a single dot among thousands still finds the eye.
                    nowCanvas.drawCircle(cx, cy, p * 0.62f, ink)
                }
                CellState.OUTSIDE -> Unit
            }
        }
        return GridLayers(base, now, bw, bh)
    }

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
