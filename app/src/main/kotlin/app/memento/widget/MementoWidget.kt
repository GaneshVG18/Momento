package app.memento.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.memento.MainActivity
import app.memento.core.format.LifeFormat
import app.memento.core.life.Granularity
import app.memento.core.life.LifeCalculator
import app.memento.core.life.LifeConfig
import app.memento.core.life.LifeGrid
import app.memento.core.life.LifeSnapshot
import app.memento.core.life.LifeState
import app.memento.core.messages.MessagePools
import app.memento.core.messages.Surface
import app.memento.core.settings.MementoSettings
import app.memento.core.settings.ThemeMode
import app.memento.mementoApp
import app.memento.ui.theme.MementoPalette
import app.memento.ui.theme.darkPalette
import app.memento.ui.theme.lightPalette
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import androidx.glance.color.ColorProvider as DayNight

/**
 * One widget, three starting sizes. The layout is chosen from the space the launcher actually
 * gives it, so resizing a small widget into a large one simply shows more.
 */
class MementoWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.mementoApp.settings
        val initial = repo.current()
        provideContent {
            val settings by repo.settings.collectAsState(initial)
            WidgetBody(settings, LocalDateTime.now())
        }
    }
}

class SmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MementoWidget()
}

class MediumWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MementoWidget()
}

class LargeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MementoWidget()
}

/** Resolved colours for the widget, following the app's theme setting. */
internal class WidgetColors(
    val background: ColorProvider,
    val ink: ColorProvider,
    val muted: ColorProvider,
    val accent: ColorProvider,
)

internal fun widgetColors(settings: MementoSettings): WidgetColors {
    val light = lightPalette(settings.accent)
    val dark = darkPalette(settings.accent, pureBlack = settings.theme == ThemeMode.BLACK)
    fun fixed(p: MementoPalette) = WidgetColors(
        ColorProvider(p.background), ColorProvider(p.ink), ColorProvider(p.inkMuted), ColorProvider(p.accent),
    )
    return when (settings.theme) {
        ThemeMode.LIGHT -> fixed(light)
        ThemeMode.DARK, ThemeMode.BLACK -> fixed(dark)
        ThemeMode.SYSTEM -> WidgetColors(
            background = DayNight(day = light.background, night = dark.background),
            ink = DayNight(day = light.ink, night = dark.ink),
            muted = DayNight(day = light.inkMuted, night = dark.inkMuted),
            accent = DayNight(day = light.accent, night = dark.accent),
        )
    }
}

internal enum class WidgetLayout { SMALL, TALL, MEDIUM, LARGE }

internal fun layoutFor(size: DpSize): WidgetLayout = when {
    size.width >= 220.dp && size.height >= 220.dp -> WidgetLayout.LARGE
    size.width >= 220.dp -> WidgetLayout.MEDIUM
    size.height >= 220.dp -> WidgetLayout.TALL
    else -> WidgetLayout.SMALL
}

@Composable
internal fun WidgetBody(settings: MementoSettings, now: LocalDateTime) {
    val colors = widgetColors(settings)
    val size = LocalSize.current
    Box(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(24.dp)
            .background(colors.background)
            .clickable(actionStartActivity<MainActivity>())
            .padding(16.dp),
    ) {
        when (val state = LifeCalculator.state(settings.life, now.toLocalDate())) {
            LifeState.NotConfigured -> Prompt(colors, "Tap to begin.")
            is LifeState.Invalid -> Prompt(colors, "Tap to check your dates.")
            is LifeState.Living -> {
                val message = MessagePools.messageAt(
                    now, settings.installSalt, Surface.WIDGET, settings.widgetFavouritesOnly, settings.favourites,
                ).text
                val inner = DpSize(size.width - 32.dp, size.height - 32.dp)
                when (layoutFor(size)) {
                    WidgetLayout.SMALL -> SmallLayout(state.snapshot, state.config, colors, inner)
                    WidgetLayout.TALL -> TallLayout(state.snapshot, state.config, settings.granularity, colors, inner)
                    WidgetLayout.MEDIUM -> MediumLayout(state.snapshot, colors, inner, message)
                    WidgetLayout.LARGE -> LargeLayout(state.snapshot, settings.granularity, colors, inner, message, now)
                }
            }
        }
    }
}

@Composable
private fun Prompt(colors: WidgetColors, text: String) {
    Column(GlanceModifier.fillMaxSize()) {
        Header(colors)
        Spacer(GlanceModifier.defaultWeight())
        Text(text, style = TextStyle(color = colors.ink, fontSize = 15.sp))
    }
}

@Composable
private fun SmallLayout(s: LifeSnapshot, config: LifeConfig, colors: WidgetColors, inner: DpSize) {
    Column(GlanceModifier.fillMaxSize()) {
        Header(colors)
        Spacer(GlanceModifier.defaultWeight())
        Hero(s, colors, maxWidth = inner.width, maxPitch = 6.dp)
        Spacer(GlanceModifier.height(10.dp))
        Bar(s, colors, inner.width, total = 20)
        Spacer(GlanceModifier.height(8.dp))
        Text(caption(config, s), style = small(colors.muted), maxLines = 1)
    }
}

@Composable
private fun TallLayout(s: LifeSnapshot, config: LifeConfig, g: Granularity, colors: WidgetColors, inner: DpSize) {
    Column(GlanceModifier.fillMaxSize()) {
        Header(colors)
        Spacer(GlanceModifier.height(14.dp))
        Hero(s, colors, maxWidth = inner.width, maxPitch = 6.dp)
        Spacer(GlanceModifier.height(6.dp))
        Text(caption(config, s), style = small(colors.muted), maxLines = 1)
        Spacer(GlanceModifier.height(14.dp))
        val gridHeight = inner.height - 14.dp - 14.dp - 6.dp - 16.dp - heroHeight(s, inner.width, 6.dp) - 14.dp
        if (gridHeight > 40.dp) Grid(s, g, colors, inner.width, gridHeight)
    }
}

@Composable
private fun MediumLayout(s: LifeSnapshot, colors: WidgetColors, inner: DpSize, message: String) {
    val showMessage = inner.height >= 100.dp
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Header(colors, GlanceModifier.defaultWeight())
            Text(LifeFormat.ageShort(s.age), style = small(colors.muted).copy(fontFamily = FontFamily.Monospace))
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Hero(s, colors, maxWidth = inner.width * 0.55f, maxPitch = 6.dp)
            Spacer(GlanceModifier.defaultWeight())
            Remaining(s, colors)
        }
        Spacer(GlanceModifier.height(10.dp))
        Bar(s, colors, inner.width, total = 40)
        if (showMessage) {
            Spacer(GlanceModifier.height(10.dp))
            Text(message, style = TextStyle(color = colors.ink, fontSize = 12.sp), maxLines = 1)
        }
    }
}

@Composable
private fun LargeLayout(s: LifeSnapshot, g: Granularity, colors: WidgetColors, inner: DpSize, message: String, now: LocalDateTime) {
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Header(colors, GlanceModifier.defaultWeight())
            Text(now.format(DateTimeFormatter.ofPattern("EEE d MMM")).uppercase(), style = small(colors.muted).copy(fontFamily = FontFamily.Monospace))
        }
        Spacer(GlanceModifier.height(14.dp))
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Hero(s, colors, maxWidth = inner.width * 0.55f, maxPitch = 7.dp)
            Spacer(GlanceModifier.defaultWeight())
            Column(horizontalAlignment = Alignment.End) {
                Text(LifeFormat.ageShort(s.age), style = TextStyle(color = colors.ink, fontSize = 15.sp, fontFamily = FontFamily.Monospace))
                Text("age", style = small(colors.muted))
                Spacer(GlanceModifier.height(6.dp))
                Remaining(s, colors)
            }
        }
        Spacer(GlanceModifier.height(14.dp))
        val messageHeight = 36.dp
        val gridHeight = inner.height - 14.dp - 14.dp - heroHeight(s, inner.width * 0.55f, 7.dp) - 14.dp - 12.dp - messageHeight
        if (gridHeight > 40.dp) Grid(s, g, colors, inner.width, gridHeight)
        Spacer(GlanceModifier.defaultWeight())
        Text(message, style = TextStyle(color = colors.ink, fontSize = 13.sp), maxLines = 2)
    }
}

@Composable
private fun Header(colors: WidgetColors, modifier: GlanceModifier = GlanceModifier) {
    val density = LocalContext.current.resources.displayMetrics.density
    val pitch = 1.6f
    val bmp = remember(density) { DotBitmaps.text("MEMENTO", pitch * density) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            ImageProvider(DotBitmaps.dot((5f * density).toInt())),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.accent),
            modifier = GlanceModifier.size(5.dp, 5.dp),
        )
        Spacer(GlanceModifier.width(6.dp))
        Image(
            ImageProvider(bmp),
            contentDescription = "MEMENTO",
            colorFilter = ColorFilter.tint(colors.ink),
            modifier = GlanceModifier.size((bmp.width / density).dp, (bmp.height / density).dp),
        )
    }
}


private fun heroPitch(text: String, maxWidth: Dp, maxPitch: Dp): Dp {
    val columns = app.memento.core.dots.DotFont.layout(text).columns + 2 + 5 // gap + small "%"
    return minOf(maxPitch, maxWidth / columns).coerceAtLeast(2.dp)
}

private fun heroHeight(s: LifeSnapshot, maxWidth: Dp, maxPitch: Dp): Dp =
    heroPitch(LifeFormat.percent(s.percentTenths), maxWidth, maxPitch) * 7

@Composable
private fun Hero(s: LifeSnapshot, colors: WidgetColors, maxWidth: Dp, maxPitch: Dp) {
    val density = LocalContext.current.resources.displayMetrics.density
    val text = LifeFormat.percent(s.percentTenths)
    val pitch = heroPitch(text, maxWidth, maxPitch)
    val small = pitch * 0.45f
    val bmp = remember(text, pitch, density) { DotBitmaps.text(text, pitch.value * density) }
    val pct = remember(small, density) { DotBitmaps.text("%", small.value * density) }
    Row(
        GlanceModifier.semantics { contentDescription = "$text percent lived" },
        verticalAlignment = Alignment.Bottom,
    ) {
        Image(
            ImageProvider(bmp),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.ink),
            modifier = GlanceModifier.size((bmp.width / density).dp, (bmp.height / density).dp),
        )
        Spacer(GlanceModifier.width(pitch * 1.2f))
        Image(
            ImageProvider(pct),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.accent),
            modifier = GlanceModifier.size((pct.width / density).dp, (pct.height / density).dp),
        )
    }
}

@Composable
private fun Remaining(s: LifeSnapshot, colors: WidgetColors) {
    Column(horizontalAlignment = Alignment.End) {
        val beyond = s.isBeyondHorizon
        Text(
            LifeFormat.grouped(if (beyond) s.daysBeyondHorizon else s.remainingDays),
            style = TextStyle(color = colors.ink, fontSize = 15.sp, fontFamily = FontFamily.Monospace),
        )
        Text(if (beyond) "days beyond" else "days ahead", style = small(colors.muted))
    }
}

@Composable
private fun Bar(s: LifeSnapshot, colors: WidgetColors, width: Dp, total: Int) {
    val density = LocalContext.current.resources.displayMetrics.density
    val heightDp = minOf(width / total, 8.dp)
    val layers = remember(s.fraction, width, total, density) {
        DotBitmaps.bar(s.fraction, total, (width.value * density).toInt(), (heightDp.value * density).toInt())
    }
    Layers(layers, colors, density, "${LifeFormat.percent(s.percentTenths)} percent")
}

@Composable
private fun Grid(s: LifeSnapshot, g: Granularity, colors: WidgetColors, width: Dp, height: Dp) {
    val density = LocalContext.current.resources.displayMetrics.density
    val grid = remember(s, g) { LifeGrid.of(s, g) }
    val base = when (g) { Granularity.WEEKS -> 52; Granularity.MONTHS -> 12; Granularity.YEARS -> 10 }
    val layers = remember(grid, width, height, density) {
        DotBitmaps.grid(grid, base, (width.value * density).toInt(), (height.value * density).toInt())
    }
    Layers(layers, colors, density, "Life grid, ${grid.completedCells} of ${grid.totalCells} lived")
}

@Composable
private fun Layers(layers: DotBitmaps.GridLayers, colors: WidgetColors, density: Float, description: String) {
    val w = (layers.widthPx / density).dp
    val h = (layers.heightPx / density).dp
    Box(GlanceModifier.size(w, h).semantics { contentDescription = description }) {
        Image(
            ImageProvider(layers.base),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.ink),
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier.size(w, h),
        )
        Image(
            ImageProvider(layers.now),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.accent),
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier.size(w, h),
        )
    }
}

private fun small(color: ColorProvider) = TextStyle(color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium)

private fun caption(config: LifeConfig, s: LifeSnapshot): String = when {
    s.isBeyondHorizon -> "beyond your horizon"
    config.customTargetDate != null -> "lived, to your date"
    else -> "of ${config.lifespanYears} years, lived"
}

