package app.memento.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import androidx.core.content.res.ResourcesCompat
import app.memento.R
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Widgets can only use the system font in a plain text view, which would put Roboto next to
 * the app's Inter and JetBrains Mono. So the widget sets its words in the app's own fonts into
 * small white bitmaps, and tints them like every other part of the widget. The result is one
 * typographic voice on the home screen and in the app.
 */
object WidgetType {

    enum class Face(val res: Int, val fallback: Typeface) {
        /** Labels and figures: JetBrains Mono Medium. */
        MONO(R.font.jetbrains_mono_500, Typeface.MONOSPACE),
        /** Figures that should sit lighter: JetBrains Mono Regular. */
        MONO_REGULAR(R.font.jetbrains_mono_400, Typeface.MONOSPACE),
        /** The daily line: Inter Light. */
        LIGHT(R.font.inter_300, Typeface.SANS_SERIF),
        /** Prompts: Inter Regular. */
        REGULAR(R.font.inter_400, Typeface.SANS_SERIF),
    }

    private val faces = HashMap<Face, Typeface>()

    private fun typeface(context: Context, face: Face): Typeface = synchronized(faces) {
        faces.getOrPut(face) {
            runCatching { ResourcesCompat.getFont(context, face.res) }.getOrNull() ?: face.fallback
        }
    }

    /**
     * Sets [text] white on transparent.
     * @param sizeSp type size; follows the phone's font-size setting like any other text
     * @param maxWidthPx the line width; single lines shrink to fit their words
     * @param trackingEm letter spacing, in ems
     * @param lineHeight line height as a multiple of the type size
     * @param alpha strength of the ink. Baked into the bitmap because widget tints drop alpha.
     */
    fun render(
        context: Context,
        text: String,
        face: Face,
        sizeSp: Float,
        maxWidthPx: Int,
        maxLines: Int = 1,
        trackingEm: Float = 0f,
        lineHeight: Float = 1.3f,
        alignEnd: Boolean = false,
        alpha: Int = 255,
    ): Bitmap {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG or TextPaint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.WHITE
            this.alpha = alpha
            typeface = typeface(context, face)
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp, context.resources.displayMetrics)
            letterSpacing = trackingEm
        }
        val limit = max(1, maxWidthPx)
        val natural = ceil(StaticLayout.getDesiredWidth(text, paint)).toInt() + 2
        val width = if (maxLines == 1 && !alignEnd) min(natural, limit) else limit
        val extra = paint.textSize * (lineHeight - 1f)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(if (alignEnd) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(extra, 1f)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        val lines = min(layout.lineCount, maxLines)
        // The last line's descent, without the spacing added after it.
        val height = max(1, layout.getLineDescent(lines - 1) + layout.getLineBaseline(lines - 1))
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        layout.draw(Canvas(bmp))
        return bmp
    }
}
