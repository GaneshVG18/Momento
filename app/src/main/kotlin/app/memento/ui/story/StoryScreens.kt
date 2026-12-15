package app.memento.ui.story

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.memento.core.story.Chapter
import app.memento.core.story.Frequency
import app.memento.core.story.Person
import app.memento.core.story.Story
import app.memento.ui.components.ButtonKind
import app.memento.ui.components.Label
import app.memento.ui.components.MementoButton
import app.memento.ui.components.Rule
import app.memento.ui.components.ScreenHeader
import app.memento.ui.components.SectionHeader
import app.memento.ui.components.Segmented
import app.memento.ui.components.SwitchRow
import app.memento.ui.onboarding.DateField
import app.memento.ui.onboarding.DateInput
import app.memento.ui.theme.LocalPalette
import app.memento.ui.theme.MementoType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
private fun StoryPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp),
    ) {
        ScreenHeader(title, onBack)
        content()
        Spacer(Modifier.height(48.dp))
    }
}

/** Every week that has a line, newest first. Tapping one opens it to change or remove. */
@Composable
fun WeeksScreen(story: StoryModel, onBack: () -> Unit, onSave: (Int, String) -> Unit) {
    val palette = LocalPalette.current
    val birth = story.birth ?: return
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    StoryPage("Weeks written", onBack) {
        Spacer(Modifier.height(16.dp))
        Text(
            "One sentence for a week you want to keep. They stay on this phone and travel only in a backup you make.",
            style = MementoType.body,
            color = palette.inkMuted,
        )
        Spacer(Modifier.height(32.dp))
        val entries = story.notes.entries.sortedByDescending { it.key }
        if (entries.isEmpty()) {
            Rule()
            Spacer(Modifier.height(20.dp))
            Text("Nothing yet. Tap any lived week on the grid, or start with this one.", style = MementoType.body, color = palette.ink)
            Spacer(Modifier.height(20.dp))
            MementoButton("Write this week", { open = story.lastWeek }, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
        }
        for ((date, text) in entries) {
            val index = Story.weekIndex(birth, date)
            Rule()
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { open = index }
                    .padding(vertical = 20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(weekTitle(index), Modifier.weight(1f))
                    Label(Story.weekStart(birth, index).year.toString())
                }
                Spacer(Modifier.height(8.dp))
                Text(text, style = MementoType.quote, color = palette.ink)
                Spacer(Modifier.height(6.dp))
                Text(weekRange(birth, index), style = MementoType.bodySmall, color = palette.inkMuted)
            }
        }
        if (entries.isNotEmpty()) Rule()
    }
    open?.let { week ->
        WeekSheet(story, week, onWeekChange = { open = it }, onSave = onSave, onDismiss = { open = null })
    }
}

/** Name the stretches of a life. Each one shades its weeks on the grid. */
@Composable
fun ChaptersScreen(
    chapters: List<Chapter>,
    birth: LocalDate,
    today: LocalDate,
    onBack: () -> Unit,
    onSave: (Chapter) -> Unit,
    onDelete: (String) -> Unit,
    startEditing: Chapter? = null,
) {
    val palette = LocalPalette.current
    var editingId by rememberSaveable { mutableStateOf(startEditing?.id) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val editing = chapters.firstOrNull { it.id == editingId } ?: startEditing?.takeIf { it.id == editingId }
    if (adding || editing != null) {
        ChapterEditor(
            chapter = editing,
            birth = birth,
            today = today,
            onCancel = { adding = false; editingId = null },
            onSave = { c ->
                onSave(c.copy(id = editing?.id ?: Story.newId(chapters.map { it.id }, System.nanoTime())))
                adding = false
                editingId = null
            },
            onDelete = editing?.let { c -> { onDelete(c.id); editingId = null } },
        )
        return
    }
    StoryPage("Chapters", onBack) {
        Spacer(Modifier.height(16.dp))
        Text(
            "A chapter is a stretch of your life with a name: a school, a city, a job, a person. It shades its weeks on the grid, so the dots start to read like a story.",
            style = MementoType.body,
            color = palette.inkMuted,
        )
        Spacer(Modifier.height(32.dp))
        val sorted = chapters.sortedBy { it.start }
        for ((i, c) in sorted.withIndex()) {
            Rule()
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(role = Role.Button) { editingId = c.id }
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(width = 22.dp, height = 10.dp)
                        .background(palette.ink.copy(alpha = if (i % 2 == 0) 0.10f else 0.20f), RoundedCornerShape(5.dp)),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.name, style = MementoType.body, color = palette.ink)
                    Text(chapterSpan(c), style = MementoType.bodySmall, color = palette.inkMuted)
                }
                Text("→", style = MementoType.body, color = palette.inkMuted)
            }
        }
        if (sorted.isNotEmpty()) Rule()
        Spacer(Modifier.height(24.dp))
        MementoButton(
            "Add a chapter",
            { adding = true },
            Modifier.fillMaxWidth(),
            kind = if (sorted.isEmpty()) ButtonKind.Primary else ButtonKind.Secondary,
            enabled = chapters.size < Story.MAX_CHAPTERS,
        )
    }
}

private val LONG_DATE = DateTimeFormatter.ofPattern("d MMM yyyy")

private fun chapterSpan(c: Chapter): String =
    c.start.format(LONG_DATE) + " – " + (c.end?.format(LONG_DATE) ?: "still going")

@Composable
private fun ChapterEditor(
    chapter: Chapter?,
    birth: LocalDate,
    today: LocalDate,
    onCancel: () -> Unit,
    onSave: (Chapter) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val palette = LocalPalette.current
    var name by rememberSaveable { mutableStateOf(chapter?.name ?: "") }
    val startInit = DateInput.of(chapter?.start)
    val endInit = DateInput.of(chapter?.end)
    var sd by rememberSaveable { mutableStateOf(startInit.day) }
    var sm by rememberSaveable { mutableStateOf(startInit.month) }
    var sy by rememberSaveable { mutableStateOf(startInit.year) }
    var ed by rememberSaveable { mutableStateOf(endInit.day) }
    var em by rememberSaveable { mutableStateOf(endInit.month) }
    var ey by rememberSaveable { mutableStateOf(endInit.year) }
    var ongoing by rememberSaveable { mutableStateOf(chapter != null && chapter.end == null) }
    val start = DateInput(sd, sm, sy).toDate()
    val end = if (ongoing) null else DateInput(ed, em, ey).toDate()
    val problem = when {
        Story.cleanName(name) == null -> null
        start == null -> if (DateInput(sd, sm, sy).isComplete) "That start date doesn't exist." else null
        start.isAfter(today) -> "A chapter starts in the past or today."
        !ongoing && end == null -> if (DateInput(ed, em, ey).isComplete) "That end date doesn't exist." else null
        end != null && end.isBefore(start) -> "The end comes before the start."
        (end ?: today).isBefore(birth) -> "That is before you were born."
        else -> null
    }
    val ready = Story.cleanName(name) != null && start != null && (ongoing || end != null) && problem == null

    StoryPage(if (chapter == null) "New chapter" else "Chapter", onCancel) {
        Spacer(Modifier.height(32.dp))
        Label("Name")
        Spacer(Modifier.height(10.dp))
        LineField(name, { name = it }, "College, Bengaluru, first job…", Story.NAME_MAX, style = MementoType.title, singleLine = true, label = "Chapter name")
        Spacer(Modifier.height(24.dp))
        Label("Started")
        Spacer(Modifier.height(12.dp))
        DateField(DateInput(sd, sm, sy), { sd = it.day; sm = it.month; sy = it.year })
        Spacer(Modifier.height(32.dp))
        SwitchRow(title = "Still going", checked = ongoing, onCheckedChange = { ongoing = it }, detail = "It grows with you, week by week.")
        if (!ongoing) {
            Spacer(Modifier.height(16.dp))
            Label("Ended")
            Spacer(Modifier.height(12.dp))
            DateField(DateInput(ed, em, ey), { ed = it.day; em = it.month; ey = it.year })
        }
        Spacer(Modifier.height(16.dp))
        Text(problem ?: " ", style = MementoType.bodySmall, color = palette.accent)
        Spacer(Modifier.height(16.dp))
        MementoButton(
            "Keep",
            { onSave(Chapter(id = chapter?.id ?: "", name = Story.cleanName(name)!!, start = start!!, end = end)) },
            Modifier.fillMaxWidth(),
            enabled = ready,
        )
        if (onDelete != null) {
            Spacer(Modifier.height(12.dp))
            MementoButton("Remove chapter", onDelete, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
        }
    }
}

/** The people someone wants more time with, and the gentle weekly nudge. */
@Composable
fun PeopleScreen(
    people: List<PersonLine>,
    nudgeDay: DayOfWeek,
    remindersOn: Boolean,
    onBack: () -> Unit,
    onSave: (Person) -> Unit,
    onDelete: (String) -> Unit,
    onNudgeDay: (DayOfWeek) -> Unit,
    onOpenReminders: () -> Unit,
    startEditing: Person? = null,
) {
    val palette = LocalPalette.current
    var editingId by rememberSaveable { mutableStateOf(startEditing?.id) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val editing = people.firstOrNull { it.person.id == editingId }?.person ?: startEditing?.takeIf { it.id == editingId }
    if (adding || editing != null) {
        PersonEditor(
            person = editing,
            onCancel = { adding = false; editingId = null },
            onSave = { p ->
                onSave(p.copy(id = editing?.id ?: Story.newId(people.map { it.person.id }, System.nanoTime())))
                adding = false
                editingId = null
            },
            onDelete = editing?.let { p -> { onDelete(p.id); editingId = null } },
        )
        return
    }
    StoryPage("Time together", onBack) {
        Spacer(Modifier.height(16.dp))
        Text(
            "How many more times you'll see someone is the one count that matters most and is easiest to forget. Add the people you want more of.",
            style = MementoType.body,
            color = palette.inkMuted,
        )
        Spacer(Modifier.height(32.dp))
        for (line in people) {
            Rule()
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(role = Role.Button) { editingId = line.person.id }
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(line.person.name, style = MementoType.body, color = palette.ink)
                    Text(
                        line.person.frequency.label + if (line.person.nudge) " · nudge on" else "",
                        style = MementoType.bodySmall,
                        color = palette.inkMuted,
                    )
                }
                Text("≈ " + app.memento.core.format.LifeFormat.grouped(line.times), style = MementoType.figure, color = palette.ink)
            }
        }
        if (people.isNotEmpty()) Rule()
        Spacer(Modifier.height(24.dp))
        MementoButton(
            "Add someone",
            { adding = true },
            Modifier.fillMaxWidth(),
            kind = if (people.isEmpty()) ButtonKind.Primary else ButtonKind.Secondary,
            enabled = people.size < Story.MAX_PEOPLE,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "The count is your own years left times how often you meet. It knows nothing about them, so read it as an estimate, never a forecast.",
            style = MementoType.bodySmall,
            color = palette.inkFaint,
        )

        if (people.any { it.person.nudge }) {
            SectionHeader("Nudge")
            Label("Day")
            Spacer(Modifier.height(12.dp))
            Segmented(
                options = listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
                selected = nudgeDay,
                label = { if (it == DayOfWeek.SATURDAY) "Saturday" else "Sunday" },
                onSelect = onNudgeDay,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (remindersOn) {
                    "Once a week, late morning, MEMENTO names one person to call or message. It takes turns."
                } else {
                    "Nudges use reminders, which are off. Turn them on to get one."
                },
                style = MementoType.bodySmall,
                color = palette.inkMuted,
            )
            if (!remindersOn) {
                Spacer(Modifier.height(16.dp))
                MementoButton("Open reminders", onOpenReminders, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
            }
        }
    }
}

@Composable
private fun PersonEditor(
    person: Person?,
    onCancel: () -> Unit,
    onSave: (Person) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by rememberSaveable { mutableStateOf(person?.name ?: "") }
    var frequency by rememberSaveable { mutableStateOf(person?.frequency ?: Frequency.MONTHLY) }
    var nudge by rememberSaveable { mutableStateOf(person?.nudge ?: false) }
    val clean = Story.cleanName(name)
    StoryPage(if (person == null) "Someone" else person.name, onCancel) {
        Spacer(Modifier.height(32.dp))
        Label("Name")
        Spacer(Modifier.height(10.dp))
        LineField(name, { name = it }, "Amma, Ravi, the school group…", Story.NAME_MAX, style = MementoType.title, singleLine = true, label = "Name")
        Spacer(Modifier.height(24.dp))
        Label("You usually meet")
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth()) {
            for (f in Frequency.entries) FrequencyRow(f, f == frequency) { frequency = f }
        }
        Spacer(Modifier.height(16.dp))
        SwitchRow(
            title = "Nudge me to reach out",
            detail = "Now and then, a quiet note on the weekend.",
            checked = nudge,
            onCheckedChange = { nudge = it },
        )
        Spacer(Modifier.height(24.dp))
        MementoButton(
            "Keep",
            { onSave(Person(id = person?.id ?: "", name = clean!!, frequency = frequency, nudge = nudge)) },
            Modifier.fillMaxWidth(),
            enabled = clean != null,
        )
        if (onDelete != null) {
            Spacer(Modifier.height(12.dp))
            MementoButton("Remove", onDelete, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
        }
    }
}

@Composable
private fun FrequencyRow(f: Frequency, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .size(14.dp)
                .then(if (selected) Modifier.background(palette.ink, CircleShape) else Modifier.border(1.dp, palette.inkFaint, CircleShape)),
        )
        Text(f.label, style = MementoType.body, color = if (selected) palette.ink else palette.inkMuted, modifier = Modifier.weight(1f))
        Label(if (f.perYear == 1) "1 a year" else "${f.perYear} a year")
    }
}
