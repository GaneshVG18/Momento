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
import androidx.glance.action.actionStartActivity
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
    val rule: ColorProvider,
)

internal fun widgetColors(settings: MementoSettings): WidgetColors {
    val light = lightPalette(settings.accent)
    val dark = darkPalette(settings.accent, pureBlack = settings.theme == ThemeMode.BLACK)
    fun fixed(p: MementoPalette) = WidgetColors(
        ColorProvider(p.background), ColorProvider(p.ink), ColorProvider(p.inkMuted), ColorProvider(p.accent),
        ColorProvider(p.rule),
    )
    return when (settings.theme) {
        ThemeMode.LIGHT -> fixed(light)
        ThemeMode.DARK, ThemeMode.BLACK -> fixed(dark)
        ThemeMode.SYSTEM -> WidgetColors(
            background = DayNight(day = light.background, night = dark.background),
            ink = DayNight(day = light.ink, night = dark.ink),
            muted = DayNight(day = light.inkMuted, night = dark.inkMuted),
            accent = DayNight(day = light.accent, night = dark.accent),
            rule = DayNight(day = light.rule, night = dark.rule),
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

/** Inset from the widget's edge. Generous, so the content never crowds the launcher's rounding. */
private val EDGE = 18.dp

@Composable
internal fun WidgetBody(settings: MementoSettings, now: LocalDateTime) {
    val colors = widgetColors(settings)
    val size = LocalSize.current
    Box(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(26.dp)
            .background(colors.background)
            .clickable(actionStartActivity<MainActivity>())
            .padding(EDGE),
    ) {
        val inner = DpSize(size.width - EDGE * 2, size.height - EDGE * 2)
        val date = now.format(DateTimeFormatter.ofPattern("EEE d MMM"))
        when (val state = LifeCalculator.state(settings.life, now.toLocalDate())) {
            LifeState.NotConfigured -> Prompt(colors, inner, "Tap to begin your count.")
            is LifeState.Invalid -> Prompt(colors, inner, "Tap to check your dates.")
            is LifeState.Living -> {
                val message = MessagePools.messageAt(
                    now, settings.installSalt, Surface.WIDGET, settings.widgetFavouritesOnly, settings.favourites,
                ).text
                when (layoutFor(size)) {
                    WidgetLayout.SMALL -> SmallLayout(state.snapshot, state.config, colors, inner)
                    WidgetLayout.TALL -> TallLayout(state.snapshot, state.config, settings.granularity, colors, inner)
                    WidgetLayout.MEDIUM -> MediumLayout(state.snapshot, state.config, colors, inner, message, date)
                    WidgetLayout.LARGE -> LargeLayout(state.snapshot, state.config, settings.granularity, colors, inner, message, date)
                }
            }
        }
    }
}

/** Height of one line of type at [sizeSp], following the phone's font size. */
@Composable
private fun lineHeight(sizeSp: Float, factor: Float = 1.2f): Dp =
    (sizeSp * factor * LocalContext.current.resources.configuration.fontScale).dp

private const val CAPS_SP = 9f

/** Room round the life grid for the ring that marks the current cell. */
private val GRID_INSET = 4.dp

/** Secondary words: the ink at 62%, like the app's muted text. */
private const val MUTED_ALPHA = 158
private const val FIGURE_SP = 13f
private const val LINE_SP = 13f

@Composable
private fun Prompt(colors: WidgetColors, inner: DpSize, text: String) {
    Column(GlanceModifier.fillMaxSize()) {
        Header(colors, inner.width, date = null)
        Spacer(GlanceModifier.defaultWeight())
        Type(text, WidgetType.Face.REGULAR, 15f, colors.ink, inner.width, maxLines = 3)
    }
}

@Composable
private fun SmallLayout(s: LifeSnapshot, config: LifeConfig, colors: WidgetColors, inner: DpSize) {
    Column(GlanceModifier.fillMaxSize()) {
        Header(colors, inner.width, date = null)
        Spacer(GlanceModifier.defaultWeight())
        Hero(s, colors, maxWidth = inner.width, maxPitch = 6.dp)
        Spacer(GlanceModifier.height(8.dp))
        Caps(caption(config, s), colors, muted = true, maxWidth = inner.width)
        Spacer(GlanceModifier.height(12.dp))
        Bar(s, colors, inner.width, total = 20)
    }
}

@Composable
private fun TallLayout(s: LifeSnapshot, config: LifeConfig, g: Granularity, colors: WidgetColors, inner: DpSize) {
    val pitch = heroPitch(s, inner.width, 6.dp)
    val fixed = lineHeight(CAPS_SP) + 16.dp + pitch * 7 + 8.dp + lineHeight(CAPS_SP) + 14.dp + 1.dp + 10.dp +
        lineHeight(FIGURE_SP) * 2 + 6.dp + 10.dp + 1.dp + 14.dp + lineHeight(CAPS_SP) + 8.dp
    Column(GlanceModifier.fillMaxSize()) {
        // Glance keeps at most ten children per row or column, so the parts are grouped.
        Column {
            Header(colors, inner.width, date = null)
            Spacer(GlanceModifier.height(16.dp))
            Hero(s, colors, maxWidth = inner.width, maxPitch = 6.dp)
            Spacer(GlanceModifier.height(8.dp))
            Caps(caption(config, s), colors, muted = true, maxWidth = inner.width)
        }
        Spacer(GlanceModifier.height(14.dp))
        Column(GlanceModifier.fillMaxWidth()) {
            Rule(colors)
            Spacer(GlanceModifier.height(10.dp))
            // A narrow column reads better as a ledger: label left, figure right.
            StatLine("Age", LifeFormat.ageShort(s.age), colors, inner.width)
            Spacer(GlanceModifier.height(6.dp))
            StatLine(daysLabel(s), daysValue(s), colors, inner.width)
            Spacer(GlanceModifier.height(10.dp))
            Rule(colors)
        }
        val gridHeight = inner.height - fixed
        if (gridHeight > 48.dp) {
            Spacer(GlanceModifier.height(14.dp))
            LifeBlock(s, g, colors, inner.width, gridHeight)
        }
    }
}

@Composable
private fun MediumLayout(s: LifeSnapshot, config: LifeConfig, colors: WidgetColors, inner: DpSize, message: String, date: String) {
    val pitch = heroPitch(s, inner.width * 0.6f, 6.dp)
    val core = lineHeight(CAPS_SP) + pitch * 7 + 8.dp + lineHeight(CAPS_SP) + 12.dp + 7.dp
    val showMessage = inner.height - core >= lineHeight(LINE_SP) + 24.dp
    Column(GlanceModifier.fillMaxSize()) {
        Header(colors, inner.width, date)
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column {
                Hero(s, colors, maxWidth = inner.width * 0.6f, maxPitch = 6.dp)
                Spacer(GlanceModifier.height(8.dp))
                Caps(caption(config, s), colors, muted = true, maxWidth = inner.width * 0.6f)
            }
            Spacer(GlanceModifier.defaultWeight())
            Column(horizontalAlignment = Alignment.End) {
                Type(daysValue(s), WidgetType.Face.MONO_REGULAR, 17f, colors.ink, inner.width * 0.38f, alignEnd = false)
                Spacer(GlanceModifier.height(3.dp))
                Caps(daysLabel(s), colors, muted = true, maxWidth = inner.width * 0.38f)
            }
        }
        Spacer(GlanceModifier.height(12.dp))
        Bar(s, colors, inner.width, total = 48)
        if (showMessage) {
            Spacer(GlanceModifier.height(12.dp))
            Type(message, WidgetType.Face.LIGHT, LINE_SP, colors.ink, inner.width)
        }
    }
}

@Composable
private fun LargeLayout(
    s: LifeSnapshot,
    config: LifeConfig,
    g: Granularity,
    colors: WidgetColors,
    inner: DpSize,
    message: String,
    date: String,
) {
    val pitch = heroPitch(s, inner.width * 0.7f, 7.dp)
    val messageHeight = measuredHeight(message, WidgetType.Face.LIGHT, LINE_SP, inner.width, maxLines = 2)
    val fixed = lineHeight(CAPS_SP) + 18.dp + pitch * 7 + 8.dp + lineHeight(CAPS_SP) + 14.dp + 1.dp + 10.dp +
        statHeight() + 10.dp + 1.dp + 14.dp + lineHeight(CAPS_SP) + 8.dp + 14.dp + messageHeight
    Column(GlanceModifier.fillMaxSize()) {
        Column {
            Header(colors, inner.width, date)
            Spacer(GlanceModifier.height(18.dp))
            Hero(s, colors, maxWidth = inner.width * 0.7f, maxPitch = 7.dp)
            Spacer(GlanceModifier.height(8.dp))
            Caps(caption(config, s), colors, muted = true, maxWidth = inner.width)
        }
        Spacer(GlanceModifier.height(14.dp))
        Column(GlanceModifier.fillMaxWidth()) {
            Rule(colors)
            Spacer(GlanceModifier.height(10.dp))
            Row(GlanceModifier.fillMaxWidth()) {
                val third = inner.width / 3
                Stat("Age", LifeFormat.ageShort(s.age), colors, third, GlanceModifier.defaultWeight())
                Stat(
                    if (s.isBeyondHorizon) "Weeks beyond" else "Weeks left",
                    LifeFormat.grouped(if (s.isBeyondHorizon) s.daysBeyondHorizon / 7 else s.remainingWeeks),
                    colors, third, GlanceModifier.defaultWeight(),
                )
                Stat(daysLabel(s), daysValue(s), colors, third, GlanceModifier.defaultWeight())
            }
            Spacer(GlanceModifier.height(10.dp))
            Rule(colors)
        }
        val gridHeight = inner.height - fixed
        if (gridHeight > 40.dp) {
            Spacer(GlanceModifier.height(14.dp))
            LifeBlock(s, g, colors, inner.width, gridHeight)
        }
        Spacer(GlanceModifier.defaultWeight())
        Spacer(GlanceModifier.height(14.dp))
        Type(message, WidgetType.Face.LIGHT, LINE_SP, colors.ink, inner.width, maxLines = 2)
    }
}

/** How tall [text] sets at [maxWidth], so the grid can take exactly the space that is left. */
@Composable
private fun measuredHeight(text: String, face: WidgetType.Face, sizeSp: Float, maxWidth: Dp, maxLines: Int): Dp {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val fontScale = context.resources.configuration.fontScale
    val widthPx = (maxWidth.value * density).toInt()
    val px = remember(text, face, sizeSp, widthPx, maxLines, fontScale) {
        WidgetType.render(context, text, face, sizeSp, widthPx, maxLines, lineHeight = 1.35f).height
    }
    return (px / density).dp
}

/** Words set in the app's own fonts, as a tinted bitmap. */
@Composable
private fun Type(
    text: String,
    face: WidgetType.Face,
    sizeSp: Float,
    color: ColorProvider,
    maxWidth: Dp,
    maxLines: Int = 1,
    tracking: Float = 0f,
    alignEnd: Boolean = false,
    description: String? = text,
    muted: Boolean = false,
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val fontScale = context.resources.configuration.fontScale
    val widthPx = (maxWidth.value * density).toInt()
    val bmp = remember(text, face, sizeSp, widthPx, maxLines, tracking, alignEnd, fontScale, muted) {
        WidgetType.render(
            context, text, face, sizeSp, widthPx, maxLines, tracking,
            lineHeight = 1.35f, alignEnd = alignEnd, alpha = if (muted) MUTED_ALPHA else 255,
        )
    }
    Image(
        ImageProvider(bmp),
        contentDescription = description,
        colorFilter = ColorFilter.tint(color),
        modifier = GlanceModifier.size((bmp.width / density).dp, (bmp.height / density).dp),
    )
}

/** Uppercase, tracked mono: the label voice of the app. */
@Composable
private fun Caps(text: String, colors: WidgetColors, muted: Boolean = false, maxWidth: Dp) {
    Type(text.uppercase(), WidgetType.Face.MONO, CAPS_SP, colors.ink, maxWidth, tracking = 0.14f, description = text, muted = muted)
}

@Composable
private fun Rule(colors: WidgetColors) {
    Box(GlanceModifier.fillMaxWidth().height(1.dp).background(colors.rule)) {}
}

@Composable
private fun statHeight(): Dp = lineHeight(CAPS_SP) + 4.dp + lineHeight(FIGURE_SP)

@Composable
private fun StatLine(label: String, value: String, colors: WidgetColors, width: Dp) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Caps(label, colors, muted = true, maxWidth = width * 0.5f)
        Spacer(GlanceModifier.defaultWeight())
        Type(value, WidgetType.Face.MONO_REGULAR, FIGURE_SP, colors.ink, width * 0.5f, alignEnd = true)
    }
}

@Composable
private fun Stat(label: String, value: String, colors: WidgetColors, width: Dp, modifier: GlanceModifier) {
    Column(modifier) {
        Caps(label, colors, muted = true, maxWidth = width - 4.dp)
        Spacer(GlanceModifier.height(4.dp))
        Type(value, WidgetType.Face.MONO_REGULAR, FIGURE_SP, colors.ink, width - 4.dp)
    }
}

@Composable
private fun Header(colors: WidgetColors, width: Dp, date: String?) {
    val density = LocalContext.current.resources.displayMetrics.density
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(
            ImageProvider(DotBitmaps.dot((6f * density).toInt())),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.accent),
            modifier = GlanceModifier.size(6.dp, 6.dp),
        )
        Spacer(GlanceModifier.width(7.dp))
        Caps("Memento", colors, maxWidth = width / 2)
        if (date != null) {
            Spacer(GlanceModifier.defaultWeight())
            Caps(date, colors, muted = true, maxWidth = width / 2)
        }
    }
}

private fun heroText(s: LifeSnapshot) = LifeFormat.percent(s.percentTenths)

/** Columns of the figure plus room for the small "%" beside it. */
private fun heroPitch(s: LifeSnapshot, maxWidth: Dp, maxPitch: Dp): Dp {
    val columns = app.memento.core.dots.DotFont.layout(heroText(s)).columns + 3.2f
    return minOf(maxPitch, maxWidth / columns).coerceAtLeast(2.dp)
}

@Composable
private fun Hero(s: LifeSnapshot, colors: WidgetColors, maxWidth: Dp, maxPitch: Dp) {
    val density = LocalContext.current.resources.displayMetrics.density
    val text = heroText(s)
    val pitch = heroPitch(s, maxWidth, maxPitch)
    val dimFrom = text.indexOf('.').let { if (it < 0) text.length else it }
    val bmp = remember(text, pitch, density) { DotBitmaps.hero(text, dimFrom, pitch.value * density) }
    Row(GlanceModifier.semantics { contentDescription = "$text percent lived" }, verticalAlignment = Alignment.Top) {
        Image(
            ImageProvider(bmp),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colors.ink),
            modifier = GlanceModifier.size((bmp.width / density).dp, (bmp.height / density).dp),
        )
        Spacer(GlanceModifier.width(pitch * 0.8f))
        Type("%", WidgetType.Face.MONO_REGULAR, (pitch.value * 2f).coerceIn(10f, 15f), colors.ink, pitch * 3, description = null, muted = true)
    }
}

private fun daysLabel(s: LifeSnapshot) = if (s.isBeyondHorizon) "Days beyond" else "Days left"

private fun daysValue(s: LifeSnapshot) = LifeFormat.grouped(if (s.isBeyondHorizon) s.daysBeyondHorizon else s.remainingDays)

@Composable
private fun Bar(s: LifeSnapshot, colors: WidgetColors, width: Dp, total: Int) {
    val density = LocalContext.current.resources.displayMetrics.density
    val heightDp = minOf(width / total, 7.dp)
    val layers = remember(s.fraction, width, total, density) {
        DotBitmaps.bar(s.fraction, total, (width.value * density).toInt(), (heightDp.value * density).toInt())
    }
    val w = (layers.widthPx / density).dp
    val h = (layers.heightPx / density).dp
    Box(GlanceModifier.size(w, h).semantics { contentDescription = "${heroText(s)} percent" }) {
        Image(ImageProvider(layers.base), contentDescription = null, colorFilter = ColorFilter.tint(colors.ink), modifier = GlanceModifier.size(w, h))
        Image(ImageProvider(layers.now), contentDescription = null, colorFilter = ColorFilter.tint(colors.accent), modifier = GlanceModifier.size(w, h))
    }
}

/** Smallest dot pitch worth drawing. Below it a finer grid turns to texture, so a coarser one is used. */
private val MIN_GRID_PITCH = 2.8.dp

internal fun widgetGranularity(s: LifeSnapshot, preferred: Granularity, widthPx: Float, heightPx: Float, density: Float): Granularity {
    val order = listOf(Granularity.WEEKS, Granularity.MONTHS, Granularity.YEARS)
    for (g in order.drop(order.indexOf(preferred))) {
        val fit = DotBitmaps.lifeFit(LifeGrid.of(s, g), widthPx, heightPx)
        if (fit.pitch >= MIN_GRID_PITCH.value * density || g == Granularity.YEARS) return g
    }
    return Granularity.YEARS
}

/** A labelled life grid: what one dot is, and how far along the years you are. */
@Composable
private fun LifeBlock(s: LifeSnapshot, preferred: Granularity, colors: WidgetColors, width: Dp, height: Dp) {
    val density = LocalContext.current.resources.displayMetrics.density
    // The grid sits inset a little, so the ring round the current cell is never cut at the edge.
    val gridHeight = height - lineHeight(CAPS_SP) - 8.dp - GRID_INSET * 2
    val inset = GRID_INSET.value * density
    val wPx = width.value * density - inset * 2
    val hPx = gridHeight.value * density
    val g = remember(s, preferred, wPx, hPx) { widgetGranularity(s, preferred, wPx, hPx, density) }
    val grid = remember(s, g) { LifeGrid.of(s, g) }
    val years = (grid.totalCells + g.columns - 1) / g.columns
    Column(GlanceModifier.fillMaxWidth()) {
        Row(GlanceModifier.fillMaxWidth()) {
            Caps(
                when (g) {
                    Granularity.WEEKS -> if (width < 170.dp) "Weeks" else "Life in weeks"
                    Granularity.MONTHS -> if (width < 170.dp) "Months" else "Life in months"
                    Granularity.YEARS -> if (width < 170.dp) "Years" else "Life in years"
                },
                colors, muted = true, maxWidth = width / 2,
            )
            Spacer(GlanceModifier.defaultWeight())
            Caps("${s.age.years} / $years", colors, muted = true, maxWidth = width / 2)
        }
        Spacer(GlanceModifier.height(8.dp))
        val outer = width
        val layers = remember(grid, wPx, hPx) { DotBitmaps.lifeGrid(grid, wPx.toInt(), hPx.toInt()) }
        val w = (layers.widthPx / density).dp
        val h = (layers.heightPx / density).dp
        Box(GlanceModifier.size(outer, h + GRID_INSET * 2).semantics { contentDescription = "Life grid, ${grid.completedCells} of ${grid.totalCells} lived" }) {
            Box(GlanceModifier.padding(start = GRID_INSET, top = GRID_INSET)) {
                Image(
                    ImageProvider(layers.base),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colors.ink),
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.size(w, h),
                )
            }
            if (layers.nowX >= 0f) {
                val markPx = (layers.pitch * 2.1f).coerceAtLeast(6f * density)
                val mark = remember(markPx, layers.pitch) { DotBitmaps.nowMark(markPx.toInt(), layers.pitch * 0.8f) }
                val left = ((layers.nowX + inset - mark.width / 2f) / density).coerceAtLeast(0f).dp
                val top = ((layers.nowY + inset - mark.height / 2f) / density).coerceAtLeast(0f).dp
                Box(GlanceModifier.size(outer, h + GRID_INSET * 2).padding(start = left, top = top)) {
                    Image(
                        ImageProvider(mark),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colors.accent),
                        modifier = GlanceModifier.size((mark.width / density).dp, (mark.height / density).dp),
                    )
                }
            }
        }
    }
}

private fun caption(config: LifeConfig, s: LifeSnapshot): String = when {
    s.isBeyondHorizon -> "Beyond your horizon"
    config.customTargetDate != null -> "Lived, to your date"
    else -> "Lived of ${config.lifespanYears} years"
}
