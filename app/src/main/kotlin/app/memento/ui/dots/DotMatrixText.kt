package app.memento.ui.dots

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.memento.core.dots.DotFont
import app.memento.ui.theme.LocalMotion

/** Share of a cell that the dot fills. The rest is the gap that makes it read as dots. */
const val DOT_FILL = 0.74f

/**
 * Text drawn in MEMENTO's dot-matrix font. [pitch] is the distance between dot centres.
 * [ghost], when set, lights every unused cell faintly, like an unlit panel.
 * Characters from [dimFrom] on are drawn in [dimColor], so "37.4" can put its weight on the 37.
 * With [reveal], the figure lights up column by column the first time it appears, like a panel
 * switching on. It stays still when the phone's animations are off.
 */
@Composable
fun DotMatrixText(
    text: String,
    pitch: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    ghost: Color? = null,
    dimFrom: Int = -1,
    dimColor: Color = color,
    reveal: Boolean = false,
    contentDescription: String = text,
) {
    val layout = remember(text) { DotFont.layout(text) }
    val lit = remember(layout) { layout.dots.map { it.column to it.row }.toHashSet() }
    val split = remember(text, dimFrom) {
        if (dimFrom in 1 until text.length) DotFont.layout(text.substring(0, dimFrom)).columns else Int.MAX_VALUE
    }
    val animate = reveal && LocalMotion.current
    val progress = remember(text) { Animatable(if (animate) 0f else 1f) }
    if (animate) {
        LaunchedEffect(text) { progress.animateTo(1f, tween(durationMillis = 900, easing = FastOutSlowInEasing)) }
    }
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
        // The lit edge sweeps left to right; each column fades in over a few columns' width.
        val front = progress.value * (layout.columns + SWEEP)
        for (d in layout.dots) {
            val a = ((front - d.column) / SWEEP).coerceIn(0f, 1f)
            if (a <= 0f) continue
            val c = if (d.column >= split) dimColor else color
            drawCircle(c, r, Offset(d.column * p + p / 2f, d.row * p + p / 2f), alpha = a)
        }
    }
}

/** Width of [text] at [pitch], for layouts that need to size around it. */
fun dotTextWidth(text: String, pitch: Dp): Dp = pitch * DotFont.layout(text).columns

val DefaultHeroPitch = 6.dp

/** Unlit cells are drawn smaller so the lit figure reads first. */
private const val GHOST_SCALE = 0.42f

/** Columns over which the reveal fades in. */
private const val SWEEP = 4f
