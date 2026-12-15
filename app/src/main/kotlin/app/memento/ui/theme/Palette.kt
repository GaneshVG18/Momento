package app.memento.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.memento.core.settings.Accent

/**
 * MEMENTO's colours. Monochrome first: ink on paper, with greys made from the ink at lower
 * alpha so they sit correctly on any background. One accent marks "now" (the current week, the
 * live percentage), and it can be switched off entirely.
 */
@Immutable
data class MementoPalette(
    val isDark: Boolean,
    val background: Color,
    val raised: Color,
    val ink: Color,
    val accent: Color,
    val onAccent: Color,
) {
    val inkMuted: Color get() = ink.copy(alpha = 0.62f)
    val inkFaint: Color get() = ink.copy(alpha = 0.38f)
    val rule: Color get() = ink.copy(alpha = 0.12f)
    val futureDot: Color get() = ink.copy(alpha = if (isDark) 0.16f else 0.13f)
}

object Swatch {
    val Paper = Color(0xFFF3F2EE)
    val PaperRaised = Color(0xFFFFFFFF)
    val Ink = Color(0xFF111111)
    val Graphite = Color(0xFF0D0D0D)
    val GraphiteRaised = Color(0xFF1A1A1A)
    val Black = Color(0xFF000000)
    val BlackRaised = Color(0xFF111111)
    val Snow = Color(0xFFEDEDEA)
    val SignalDay = Color(0xFFE0301E)
    val SignalNight = Color(0xFFFF4A36)
}

fun lightPalette(accent: Accent) = MementoPalette(
    isDark = false,
    background = Swatch.Paper,
    raised = Swatch.PaperRaised,
    ink = Swatch.Ink,
    accent = if (accent == Accent.SIGNAL) Swatch.SignalDay else Swatch.Ink,
    onAccent = Color.White,
)

fun darkPalette(accent: Accent, pureBlack: Boolean) = MementoPalette(
    isDark = true,
    background = if (pureBlack) Swatch.Black else Swatch.Graphite,
    raised = if (pureBlack) Swatch.BlackRaised else Swatch.GraphiteRaised,
    ink = Swatch.Snow,
    accent = if (accent == Accent.SIGNAL) Swatch.SignalNight else Swatch.Snow,
    onAccent = if (accent == Accent.SIGNAL) Color.White else Swatch.Ink,
)

val LocalPalette = staticCompositionLocalOf { lightPalette(Accent.SIGNAL) }
