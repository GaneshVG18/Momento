package app.memento.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.memento.R

/** Inter for reading, JetBrains Mono for labels and figures. Both SIL Open Font License 1.1. */
val Inter = FontFamily(
    Font(R.font.inter_300, FontWeight.Light),
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold),
)

val Mono = FontFamily(
    Font(R.font.jetbrains_mono_400, FontWeight.Normal),
    Font(R.font.jetbrains_mono_500, FontWeight.Medium),
)

/** A strict, small type scale in the Swiss manner: few sizes, set flush left. */
object MementoType {
    /** Big statements: onboarding titles. */
    val display = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Light, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-0.02).em)
    val title = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.01).em)
    val body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp)
    val bodySmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
    /** The daily line. Light and roomy so it reads as a thought, not as UI. */
    val quote = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Light, fontSize = 20.sp, lineHeight = 28.sp, letterSpacing = (-0.005).em)
    /** Uppercase tracked labels: MEMENTO, AGE, WEEKS. */
    val label = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.14.em)
    /** Figures in stat blocks. */
    val figure = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 20.sp, lineHeight = 24.sp)
    val figureLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.02).em)
    val button = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.12.em)
}
