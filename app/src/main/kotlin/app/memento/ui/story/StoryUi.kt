package app.memento.ui.story

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.memento.core.format.LifeFormat
import app.memento.core.life.Granularity
import app.memento.core.life.LifeGrid
import app.memento.core.life.LifeSnapshot
import app.memento.core.settings.MementoSettings
import app.memento.core.story.Band
import app.memento.core.story.Chapter
import app.memento.core.story.Frequency
import app.memento.core.story.Person
import app.memento.core.story.Story
import app.memento.ui.components.ButtonKind
import app.memento.ui.components.Label
import app.memento.ui.components.MementoButton
import app.memento.ui.components.NavRow
import app.memento.ui.components.Rule
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** One person with the rough count of times left together. */
@Immutable
data class PersonLine(val person: Person, val times: Long)

/** Everything of the person's own story that the home screen shows next to the grid. */
@Immutable
data class StoryModel(
    val birth: LocalDate?,
    val notes: Map<LocalDate, String>,
    /** Grid cells, in the grid's own granularity, that hold a line. */
    val notedCells: Set<Int>,
    val bands: List<Band>,
    val people: List<PersonLine>,
    /** The last week cell that can take a line: this week. */
    val lastWeek: Int,
    val chapters: List<Chapter>,
    val today: LocalDate,
) {
    val weeksWritten: Int get() = notes.size

    fun noteFor(index: Int): String? = birth?.let { b -> notes.entries.firstOrNull { Story.weekIndex(b, it.key) == index }?.value }

    companion object {
        val EMPTY = StoryModel(null, emptyMap(), emptySet(), emptyList(), emptyList(), -1, emptyList(), LocalDate.of(1970, 1, 1))

        fun of(settings: MementoSettings, snapshot: LifeSnapshot, grid: LifeGrid): StoryModel {
            val birth = snapshot.birthDate
            val weeks = LifeGrid.of(snapshot, Granularity.WEEKS)
            return StoryModel(
                birth = birth,
                notes = settings.weekNotes,
                notedCells = Story.notedCells(birth, settings.weekNotes, grid.granularity),
                bands = Story.bands(birth, snapshot.today, settings.chapters, grid),
                people = settings.people.map { PersonLine(it, Story.timesTogether(snapshot, it)) },
                lastWeek = if (weeks.currentIndex >= 0) weeks.currentIndex else weeks.totalCells - 1,
                chapters = settings.chapters.sortedBy { it.start },
                today = snapshot.today,
            )
        }
    }
}

private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM")
private val DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy")

/** "9 Dec – 15 Dec 2026", or across a new year "29 Dec 2025 – 4 Jan 2026". */
fun weekRange(birth: LocalDate, index: Int): String {
    val start = Story.weekStart(birth, index)
    val end = Story.weekEnd(birth, index)
    val first = if (start.year == end.year) start.format(DAY_MONTH) else start.format(DAY_MONTH_YEAR)
    return "$first – ${end.format(DAY_MONTH_YEAR)}"
}

/** "Age 17 · week 29" for week cell [index]. */
fun weekTitle(index: Int): String = "Age ${index / 52} · week ${index % 52 + 1}"

/** "2014 – 2018", "2025 – now", or one year when it starts and ends in it. */
fun chapterYears(c: Chapter): String {
    val end = c.end
    return when {
        end == null -> "${c.start.year} – now"
        end.year == c.start.year -> c.start.year.toString()
        else -> "${c.start.year} – ${end.year}"
    }
}

/** How a count of times together is said for a frequency. Weekly meetings count weekends. */
fun togetherPhrase(line: PersonLine): String {
    val unit = if (line.person.frequency == Frequency.WEEKLY) "weekends" else "times"
    return "more $unit, if you keep meeting ${line.person.frequency.label.lowercase()}"
}

/**
 * A text line on a hairline, the way every input in MEMENTO looks. Grows to a few lines and
 * shows how much room is left only once it starts to run out.
 */
@Composable
fun LineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    maxLength: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MementoType.quote,
    singleLine: Boolean = false,
    label: String = placeholder,
) {
    val palette = LocalPalette.current
    Column(modifier) {
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(it.replace('\n', ' ').take(maxLength)) },
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 4,
            textStyle = style.copy(color = palette.ink),
            cursorBrush = SolidColor(palette.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = style, color = palette.inkFaint)
                    inner()
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        Rule()
        val left = maxLength - value.length
        Spacer(Modifier.height(6.dp))
        Label(if (left <= 30) "$left left" else " ", color = if (left <= 10) palette.accent else palette.inkFaint)
    }
}

/** The week sheet as a dialog over the home screen. */
@Composable
fun WeekSheet(
    story: StoryModel,
    week: Int,
    onWeekChange: (Int) -> Unit,
    onSave: (Int, String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            WeekSheetContent(story, week, onWeekChange, onSave, onDismiss)
        }
    }
}

/**
 * One week of a life: when it was, which chapter it belongs to, and one sentence about it.
 * Only lived weeks open; arrows step through neighbours without closing the sheet.
 */
@Composable
fun WeekSheetContent(
    story: StoryModel,
    week: Int,
    onWeekChange: (Int) -> Unit,
    onSave: (Int, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalPalette.current
    val birth = story.birth ?: return
    val existing = story.noteFor(week)
    var text by rememberSaveable(week) { mutableStateOf(existing ?: "") }
    val chapters = story.chapters.filter {
        !it.start.isAfter(Story.weekEnd(birth, week)) && !(it.end ?: story.today).isBefore(Story.weekStart(birth, week))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(palette.raised, RoundedCornerShape(6.dp))
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(weekTitle(week), Modifier.weight(1f))
            StepButton("←", "Previous week", enabled = week > 0) { onWeekChange(week - 1) }
            Spacer(Modifier.width(8.dp))
            StepButton("→", "Next week", enabled = week < story.lastWeek) { onWeekChange(week + 1) }
        }
        Spacer(Modifier.height(4.dp))
        Text(weekRange(birth, week), style = MementoType.title, color = palette.ink, modifier = Modifier.semantics { heading() })
        if (chapters.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(chapters.joinToString(" · ") { it.name }, style = MementoType.bodySmall, color = palette.inkMuted)
        }
        Spacer(Modifier.height(28.dp))
        LineField(
            value = text,
            onValueChange = { text = it },
            placeholder = if (week == story.lastWeek) "One line for this week" else "One line for that week",
            maxLength = Story.NOTE_MAX,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val changed = Story.cleanNote(text) != existing
            MementoButton(
                if (changed || existing == null) "Keep" else "Done",
                { if (changed) onSave(week, text); onDismiss() },
                Modifier.weight(1f),
                enabled = text.isNotBlank() || existing != null,
            )
            if (existing != null) {
                MementoButton("Remove", { onSave(week, ""); onDismiss() }, kind = ButtonKind.Secondary)
            } else {
                MementoButton("Close", onDismiss, kind = ButtonKind.Quiet)
            }
        }
    }
}

@Composable
private fun StepButton(text: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .size(44.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MementoType.figure, color = if (enabled) palette.ink else palette.rule)
    }
}

/**
 * Under the grid on the home screen: chapters as a key to the bands, how many weeks have a
 * line, and the people the person wants more time with.
 */
@Composable
fun StorySection(
    story: StoryModel,
    onOpenWeeks: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenPeople: () -> Unit,
) {
    val palette = LocalPalette.current
    if (story.bands.isNotEmpty()) {
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (band in story.bands.distinctBy { it.chapter.id }.takeLast(6)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(width = 22.dp, height = 10.dp)
                            .background(palette.ink.copy(alpha = if (band.tone == 0) 0.10f else 0.20f), RoundedCornerShape(5.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(band.chapter.name, style = MementoType.bodySmall, color = palette.ink, modifier = Modifier.weight(1f), maxLines = 1)
                    Label(chapterYears(band.chapter))
                }
            }
        }
    }

    Spacer(Modifier.height(40.dp))
    Label("Your story", Modifier.semantics { heading() })
    Spacer(Modifier.height(12.dp))
    Rule()
    NavRow(
        title = when (story.weeksWritten) {
            0 -> "No weeks written yet"
            1 -> "1 week written"
            else -> "${story.weeksWritten} weeks written"
        },
        detail = if (story.weeksWritten == 0) "Tap a lived week on the grid to give it a line." else "Open rings on the grid. Tap one to read it.",
        onClick = onOpenWeeks,
    )
    Rule()
    NavRow(
        title = "Chapters",
        detail = if (story.chapters.isEmpty()) "Name the stretches of your life: school, a city, a job." else LifeFormat.plural(story.chapters.size, "chapter"),
        onClick = onOpenChapters,
    )
    Rule()

    Spacer(Modifier.height(40.dp))
    Label("Time together", Modifier.semantics { heading() })
    Spacer(Modifier.height(12.dp))
    Rule()
    if (story.people.isEmpty()) {
        NavRow(
            title = "Add someone",
            detail = "See roughly how many more times you'll see the people who matter.",
            onClick = onOpenPeople,
        )
        Rule()
    } else {
        for (line in story.people) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(role = Role.Button, onClick = onOpenPeople)
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(line.person.name, style = MementoType.body, color = palette.ink, maxLines = 1)
                    Text(togetherPhrase(line), style = MementoType.bodySmall, color = palette.inkMuted)
                }
                Spacer(Modifier.width(16.dp))
                Text("≈ " + LifeFormat.grouped(line.times), style = MementoType.figure, color = palette.ink)
            }
            Rule()
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "An estimate from your own horizon, not a promise. Nobody knows the real number, which is the point.",
            style = MementoType.bodySmall,
            color = palette.inkFaint,
        )
    }
}
