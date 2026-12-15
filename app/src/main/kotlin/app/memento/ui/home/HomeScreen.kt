package app.memento.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.memento.core.format.LifeFormat
import app.memento.core.life.Granularity
import app.memento.core.life.LifeConfig
import app.memento.core.life.LifeGrid
import app.memento.core.life.LifeSnapshot
import app.memento.core.messages.Message
import app.memento.core.story.Story
import app.memento.ui.story.StoryModel
import app.memento.ui.story.StorySection
import app.memento.ui.story.WeekSheet
import app.memento.ui.components.ButtonKind
import app.memento.ui.components.DotProgressBar
import app.memento.ui.components.Label
import app.memento.ui.components.LifeGridView
import app.memento.ui.components.MementoButton
import app.memento.ui.components.Rule
import app.memento.ui.components.Stat
import app.memento.ui.components.Wordmark
import app.memento.ui.dots.DotMatrixText
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Everything the home screen shows. Built from settings and the clock, so it is easy to preview and test. */
data class HomeModel(
    val config: LifeConfig,
    val snapshot: LifeSnapshot,
    val grid: LifeGrid,
    val message: Message,
    val isFavourite: Boolean,
    val canPinWidget: Boolean,
    val story: StoryModel = StoryModel.EMPTY,
)

@Composable
fun HomeScreen(
    model: HomeModel,
    onOpenSettings: () -> Unit,
    onToggleFavourite: () -> Unit,
    onPinWidget: () -> Unit,
    onSaveNote: (Int, String) -> Unit = { _, _ -> },
    onOpenWeeks: () -> Unit = {},
    onOpenChapters: () -> Unit = {},
    onOpenPeople: () -> Unit = {},
) {
    val palette = LocalPalette.current
    val story = model.story
    var sheetWeek by rememberSaveable { mutableStateOf<Int?>(null) }
    val s = model.snapshot
    val horizonText = horizonPhrase(model.config)
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Wordmark(Modifier.weight(1f))
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onOpenSettings)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) { Label("Settings", color = palette.ink) }
        }
        Label(s.today.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy")))

        Spacer(Modifier.height(48.dp))
        if (s.isBirthday) {
            Label("Happy birthday", color = palette.accent)
            Spacer(Modifier.height(16.dp))
        }
        val percent = LifeFormat.percent(s.percentTenths)
        Row(verticalAlignment = Alignment.Top) {
            DotMatrixText(
                text = percent,
                pitch = 10.dp,
                color = palette.ink,
                ghost = palette.ink.copy(alpha = 0.09f),
                dimFrom = percent.indexOf('.'),
                dimColor = palette.inkFaint,
                reveal = true,
                contentDescription = "$percent percent of your $horizonText lived",
            )
            Spacer(Modifier.width(8.dp))
            Text("%", style = MementoType.figure, color = palette.inkMuted, modifier = Modifier.clearAndSetSemantics { })
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (s.isBeyondHorizon) "Your $horizonText is behind you. Every day now is extra." else "of your $horizonText, lived.",
            style = MementoType.body,
            color = palette.inkMuted,
        )
        Spacer(Modifier.height(24.dp))
        DotProgressBar(s.fraction)

        Spacer(Modifier.height(32.dp))
        Rule()
        Row(Modifier.fillMaxWidth()) {
            Stat("Age", LifeFormat.ageLong(s.age), Modifier.weight(1f))
        }
        Rule()
        Row(Modifier.fillMaxWidth()) {
            Stat("Weeks lived", LifeFormat.grouped(s.elapsedWeeks), Modifier.weight(1f))
            Stat(
                if (s.isBeyondHorizon) "Days beyond" else "Weeks ahead",
                LifeFormat.grouped(if (s.isBeyondHorizon) s.daysBeyondHorizon else s.remainingWeeks),
                Modifier.weight(1f),
            )
        }
        Rule()
        Row(Modifier.fillMaxWidth()) {
            Stat("Days lived", LifeFormat.grouped(s.elapsedDays), Modifier.weight(1f))
            Stat("Days ahead", LifeFormat.grouped(s.remainingDays), Modifier.weight(1f))
        }
        Rule()

        Spacer(Modifier.height(40.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("Today", Modifier.weight(1f).semantics { heading() })
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Checkbox, onClick = onToggleFavourite),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Label(if (model.isFavourite) "Saved" else "Save", color = if (model.isFavourite) palette.accent else palette.ink)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(model.message.text, style = MementoType.quote, color = palette.ink)

        Spacer(Modifier.height(48.dp))
        Label(gridTitle(model.grid.granularity), Modifier.semantics { heading() })
        Spacer(Modifier.height(12.dp))
        Legend()
        Spacer(Modifier.height(16.dp))
        LifeGridView(
            model.grid,
            description = "Life grid: ${model.grid.completedCells} of ${model.grid.totalCells} " +
                "${unitName(model.grid.granularity)} lived. Tap a lived ${unitName(model.grid.granularity).dropLast(1)} to write a line for it.",
            noted = story.notedCells,
            bands = story.bands,
            onCellTap = story.birth?.let { birth ->
                { cell -> sheetWeek = Story.firstWeekOfCell(birth, cell, model.grid.granularity).coerceIn(0, story.lastWeek) }
            },
        )
        Spacer(Modifier.height(12.dp))
        Text(gridCaption(model.grid, model.config), style = MementoType.bodySmall, color = palette.inkMuted)
        if (story.birth != null) StorySection(story, onOpenWeeks, onOpenChapters, onOpenPeople)

        if (model.canPinWidget) {
            Spacer(Modifier.height(40.dp))
            MementoButton("Add widget to home screen", onPinWidget, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
        }
        Spacer(Modifier.height(40.dp))
        Label("Nothing leaves this phone", color = palette.inkFaint)
        Spacer(Modifier.height(32.dp))
    }
    sheetWeek?.let { week ->
        WeekSheet(story, week, onWeekChange = { sheetWeek = it }, onSave = onSaveNote, onDismiss = { sheetWeek = null })
    }
}

@Composable
private fun Legend() {
    val palette = LocalPalette.current
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(palette.ink, "Lived")
        LegendItem(palette.accent, "Now")
        LegendItem(palette.futureDot, "Ahead")
    }
}

@Composable
private fun LegendItem(color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        Label(text)
    }
}

fun horizonPhrase(config: LifeConfig): String =
    if (config.customTargetDate != null) {
        "horizon of " + config.customTargetDate!!.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    } else {
        "${config.lifespanYears}-year horizon"
    }

private fun gridTitle(g: Granularity) = when (g) {
    Granularity.WEEKS -> "Your life in weeks"
    Granularity.MONTHS -> "Your life in months"
    Granularity.YEARS -> "Your life in years"
}

private fun unitName(g: Granularity) = when (g) {
    Granularity.WEEKS -> "weeks"
    Granularity.MONTHS -> "months"
    Granularity.YEARS -> "years"
}

private fun gridCaption(grid: LifeGrid, config: LifeConfig): String {
    val rows = (grid.totalCells + 51) / 52
    return when (grid.granularity) {
        Granularity.WEEKS -> "Each row is one year of your life, from birthday to birthday. $rows rows of 52 weeks."
        Granularity.MONTHS -> "Each row is two years of your life, 24 months."
        Granularity.YEARS -> "Each dot is one year of your life, ten to a row."
    } + if (config.customTargetDate == null) "" else " The last row ends at your chosen date."
}

