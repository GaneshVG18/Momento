package app.memento.ui.dots

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.memento.core.dots.DotFont

/** Share of a cell that the dot fills. The rest is the gap that makes it read as dots. */
const val DOT_FILL = 0.74f

/**
 * Text drawn in MEMENTO's dot-matrix font. [pitch] is the distance between dot centres.
 * [ghost], when set, lights every unused cell faintly, like an unlit panel.
 */
@Composable
fun DotMatrixText(
    text: String,
    pitch: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    ghost: Color? = null,
    contentDescription: String = text,
) {
    val layout = remember(text) { DotFont.layout(text) }
    val lit = remember(layout) { layout.dots.map { it.column to it.row }.toHashSet() }
    Canvas(
        modifier
            .size(pitch * layout.columns, pitch * layout.rows)
            .semantics { this.contentDescription = contentDescription },
    ) {
        val p = pitch.toPx()
        val r = p * DOT_FILL / 2f
        if (ghost != null) {
            for (c in 0 until layout.columns) for (row in 0 until layout.rows) {
                if ((c to row) !in lit) drawCircle(ghost, r * GHOST_SCALE, Offset(c * p + p / 2f, row * p + p / 2f))
            }
        }
        for (d in layout.dots) drawCircle(color, r, Offset(d.column * p + p / 2f, d.row * p + p / 2f))
    }
}

/** Width of [text] at [pitch], for layouts that need to size around it. */
fun dotTextWidth(text: String, pitch: Dp): Dp = pitch * DotFont.layout(text).columns

val DefaultHeroPitch = 6.dp

/** Unlit cells are drawn smaller so the lit figure reads first. */
private const val GHOST_SCALE = 0.5f
