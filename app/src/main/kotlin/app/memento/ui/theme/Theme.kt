package app.memento.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import app.memento.core.settings.Accent
import app.memento.core.settings.ThemeMode

fun paletteFor(theme: ThemeMode, accent: Accent, systemDark: Boolean): MementoPalette = when (theme) {
    ThemeMode.LIGHT -> lightPalette(accent)
    ThemeMode.DARK -> darkPalette(accent, pureBlack = false)
    ThemeMode.BLACK -> darkPalette(accent, pureBlack = true)
    ThemeMode.SYSTEM -> if (systemDark) darkPalette(accent, pureBlack = false) else lightPalette(accent)
}

/**
 * Whether MEMENTO may move: the hero's reveal and the pulse of the current week. Off unless the
 * activity turns it on, so previews and screenshots are still, and off when the phone's
 * animations are switched off.
 */
val LocalMotion = staticCompositionLocalOf { false }

/**
 * Material 3 is used only for its plumbing (dialogs, ripples, text selection). The scheme is
 * derived from MEMENTO's palette so nothing purple or tonal leaks in from the defaults.
 */
@Composable
fun MementoTheme(
    theme: ThemeMode = ThemeMode.SYSTEM,
    accent: Accent = Accent.SIGNAL,
    motion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val palette = remember(theme, accent, systemDark) { paletteFor(theme, accent, systemDark) }
    val scheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent, onPrimary = palette.onAccent,
            secondary = palette.ink, onSecondary = palette.background,
            background = palette.background, onBackground = palette.ink,
            surface = palette.raised, onSurface = palette.ink,
            surfaceVariant = palette.raised, onSurfaceVariant = palette.inkMuted,
            surfaceContainerHigh = palette.raised, surfaceContainer = palette.raised,
            outline = palette.inkFaint, outlineVariant = palette.rule,
        )
    } else {
        lightColorScheme(
            primary = palette.accent, onPrimary = palette.onAccent,
            secondary = palette.ink, onSecondary = palette.background,
            background = palette.background, onBackground = palette.ink,
            surface = palette.raised, onSurface = palette.ink,
            surfaceVariant = palette.raised, onSurfaceVariant = palette.inkMuted,
            surfaceContainerHigh = palette.raised, surfaceContainer = palette.raised,
            outline = palette.inkFaint, outlineVariant = palette.rule,
        )
    }
    CompositionLocalProvider(LocalPalette provides palette, LocalMotion provides motion) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
