package app.memento.wallpaper

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import app.memento.core.format.LifeFormat
import app.memento.core.life.CellState
import app.memento.core.life.Granularity
import app.memento.core.life.LifeGrid
import app.memento.core.life.LifeSnapshot
import app.memento.core.settings.MementoSettings
import app.memento.core.settings.ThemeMode
import app.memento.core.story.Band
import app.memento.core.story.Story
import app.memento.ui.theme.MementoPalette
import app.memento.ui.theme.darkPalette
import app.memento.ui.theme.lightPalette

/** What one frame of the wallpaper shows. Built once per draw from settings and today's date. */
class WallpaperFrame(
    val grid: LifeGrid,
    val snapshot: LifeSnapshot,
    val noted: Set<Int>,
    val bands: List<Band>,
    val palette: MementoPalette,
) {
    companion object {
        fun of(settings: MementoSettings, snapshot: LifeSnapshot, systemDark: Boolean): WallpaperFrame {
            val grid = LifeGrid.of(snapshot, Granularity.WEEKS)
            val palette = when (settings.theme) {
                ThemeMode.LIGHT -> lightPalette(settings.accent)
                ThemeMode.DARK -> darkPalette(settings.accent, pureBlack = false)
                ThemeMode.BLACK -> darkPalette(settings.accent, pureBlack = true)
                ThemeMode.SYSTEM -> if (systemDark) darkPalette(settings.accent, pureBlack = true) else lightPalette(settings.accent)
            }
            return WallpaperFrame(
                grid = grid,
                snapshot = snapshot,
                noted = Story.notedCells(snapshot.birthDate, settings.weekNotes, Granularity.WEEKS),
                bands = Story.bands(snapshot.birthDate, snapshot.today, settings.chapters, grid),
                palette = palette,
            )
        }
    }
}

/**
 * Draws the weeks wallpaper onto any canvas: the same grid as the app, with the top third left
 * clear for the clock and the bottom clear for the dock. Plain Canvas calls, no bitmaps kept,
 * so a frame costs a few milliseconds and nothing is held between frames.
 */
object WeeksWallpaperArt {

    private const val PER_ROW = 52
    private const val DECADE_ROWS = 10
    private const val DECADE_GAP = 0.9f

    fun draw(canvas: Canvas, width: Int, height: Int, frame: WallpaperFrame, mono: Typeface?) {
        val pal = frame.palette
        val ink = pal.ink.toArgb()
        canvas.drawColor(pal.background.toArgb())
        val grid = frame.grid
        val rows = (grid.totalCells + PER_ROW - 1) / PER_ROW
        val gaps = (rows - 1) / DECADE_ROWS
        val marginX = width * 0.09f
        val top = height * 0.30f
        val bottom = height * 0.13f
        val captionRoom = width * 0.075f
        val p = minOf((width - 2 * marginX) / PER_ROW, (height - top - bottom - captionRoom) / (rows + gaps * DECADE_GAP))
        val left = (width - p * PER_ROW) / 2f
        fun rowTop(row: Int) = top + (row + (row / DECADE_ROWS) * DECADE_GAP) * p

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        // Chapters: faint washes behind the dots, one strip per row.
        for (band in frame.bands) {
            fill.color = ink
            fill.alpha = ((if (band.tone == 0) 0.08f else 0.15f) * 255).toInt()
            var i = band.cells.first
            while (i <= band.cells.last) {
                val row = i / PER_ROW
                val last = minOf(band.cells.last, row * PER_ROW + PER_ROW - 1)
                val inset = p * 0.06f
                val joinsAbove = row % DECADE_ROWS != 0 && row * PER_ROW - 1 >= band.cells.first
                val joinsBelow = (row + 1) % DECADE_ROWS != 0 && (row + 1) * PER_ROW <= band.cells.last
                val rect = RectF(
                    left + (i % PER_ROW) * p + inset,
                    rowTop(row) + if (joinsAbove) 0f else inset,
                    left + (last + 1 - row * PER_ROW) * p - inset,
                    rowTop(row) + p - if (joinsBelow) 0f else inset,
                )
                val c = p * 0.35f
                val top = if (joinsAbove) 0f else c
                val bottom = if (joinsBelow) 0f else c
                val path = Path().apply {
                    addRoundRect(rect, floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom), Path.Direction.CW)
                }
                canvas.drawPath(path, fill)
                i = last + 1
            }
        }

        val r = p * 0.27f
        val futureAlpha = ((if (pal.isDark) 0.16f else 0.13f) * 255).toInt()
        for (i in 0 until grid.totalCells) {
            val row = i / PER_ROW
            val cx = left + (i % PER_ROW) * p + p / 2f
            val cy = rowTop(row) + p / 2f
            when (grid.stateOf(i)) {
                CellState.PAST -> if (i in frame.noted) {
                    stroke.color = ink
                    stroke.strokeWidth = p * 0.13f
                    canvas.drawCircle(cx, cy, p * 0.27f, stroke)
                } else {
                    fill.color = ink
                    canvas.drawCircle(cx, cy, r, fill)
                }
                CellState.CURRENT -> {
                    fill.color = pal.accent.toArgb()
                    canvas.drawCircle(cx, cy, p * 0.42f, fill)
                    stroke.color = pal.accent.toArgb()
                    stroke.strokeWidth = p * 0.16f
                    canvas.drawCircle(cx, cy, p * 1.15f, stroke)
                }
                CellState.FUTURE -> {
                    fill.color = ink
                    fill.alpha = futureAlpha
                    canvas.drawCircle(cx, cy, r, fill)
                }
                CellState.OUTSIDE -> Unit
            }
        }

        // One quiet line under the grid: which week this is, and how far along.
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mono ?: Typeface.MONOSPACE
            textSize = width * 0.026f
            letterSpacing = 0.14f
            color = pal.inkMuted.toArgb()
        }
        val baseline = rowTop(rows - 1) + p + captionRoom * 0.72f
        val week = if (grid.currentIndex >= 0) grid.currentIndex + 1 else grid.totalCells
        canvas.drawText(
            "WEEK ${LifeFormat.grouped(week.toLong())} OF ${LifeFormat.grouped(grid.totalCells.toLong())}",
            left + p * 0.2f,
            baseline,
            text,
        )
        text.textAlign = Paint.Align.RIGHT
        canvas.drawText(LifeFormat.percent(frame.snapshot.percentTenths) + "%", left + p * PER_ROW - p * 0.2f, baseline, text)
    }
}
