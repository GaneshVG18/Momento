package app.memento.core.story

import app.memento.core.life.Granularity
import app.memento.core.life.LifeGrid
import app.memento.core.life.LifeSnapshot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/**
 * A named stretch of life, such as "College" or "Synacor". [end] is null while it is still going.
 * Chapters may overlap; the grid draws them in the order they start.
 */
data class Chapter(
    val id: String,
    val name: String,
    val start: LocalDate,
    val end: LocalDate? = null,
)

/** How often the person usually sees someone. Only used for a rough count, never a prediction. */
enum class Frequency(val perYear: Int, val label: String) {
    WEEKLY(52, "Every week"),
    FORTNIGHTLY(26, "Every two weeks"),
    MONTHLY(12, "Every month"),
    FEW_MONTHS(4, "Every few months"),
    YEARLY(1, "Once a year"),
}

/** Someone the person wants to make time for. Only a name is stored, nothing else about them. */
data class Person(
    val id: String,
    val name: String,
    val frequency: Frequency,
    /** A gentle weekly note to call or message them, when reminders are on. */
    val nudge: Boolean = false,
)

/** A chapter laid onto the grid: the cells it covers and which of two tones it takes. */
data class Band(val chapter: Chapter, val cells: IntRange, val tone: Int)

/**
 * The parts of MEMENTO that tell the person's own story: a line for a week, chapters, people.
 * Pure rules, so they are tested without Android.
 */
object Story {

    /** One sentence, about the length of a text message. */
    const val NOTE_MAX = 140
    const val NAME_MAX = 40
    const val MAX_CHAPTERS = 40
    const val MAX_PEOPLE = 20

    private const val DAYS_PER_YEAR = 365.2425

    /**
     * The index of the week cell that holds [date], the same cell the weeks grid draws.
     * Notes are stored by a date inside their week, so if the birth date is corrected later a
     * note still belongs to the week that holds that date.
     */
    fun weekIndex(birth: LocalDate, date: LocalDate): Int = LifeGrid.cellIndex(birth, date, Granularity.WEEKS)

    /** The first day of week cell [index]. Row = year of age, 52 cells of 7 days from the birthday. */
    fun weekStart(birth: LocalDate, index: Int): LocalDate =
        birth.plusYears((index / 52).toLong()).plusDays(7L * (index % 52))

    /** The last day of week cell [index]. The 52nd cell also holds the one or two spare days. */
    fun weekEnd(birth: LocalDate, index: Int): LocalDate =
        if (index % 52 == 51) birth.plusYears((index / 52 + 1).toLong()).minusDays(1) else weekStart(birth, index).plusDays(6)

    /** The first week cell inside a grid cell of another granularity, for taps on a months or years grid. */
    fun firstWeekOfCell(birth: LocalDate, cell: Int, granularity: Granularity): Int = when (granularity) {
        Granularity.WEEKS -> cell
        Granularity.MONTHS -> weekIndex(birth, birth.plusMonths(cell.toLong()))
        Granularity.YEARS -> cell * 52
    }

    /** Notes keyed by their week cell. Two notes that land in one week keep the newest date's text. */
    fun notesByWeek(birth: LocalDate, notes: Map<LocalDate, String>): Map<Int, String> =
        notes.entries.sortedBy { it.key }.associate { weekIndex(birth, it.key) to it.value }

    /** The grid cells that hold at least one note, for any granularity. */
    fun notedCells(birth: LocalDate, notes: Map<LocalDate, String>, granularity: Granularity): Set<Int> =
        notes.keys.mapTo(HashSet()) { LifeGrid.cellIndex(birth, it, granularity) }

    /**
     * The notes after writing [text] for week cell [index]: any older note in that week is
     * replaced, and a blank text removes the week's note. Stored under the week's first day.
     */
    fun withNote(notes: Map<LocalDate, String>, birth: LocalDate, index: Int, text: String): Map<LocalDate, String> {
        val kept = notes.filterKeys { weekIndex(birth, it) != index }
        val clean = cleanNote(text) ?: return kept
        return kept + (weekStart(birth, index) to clean)
    }

    /** Trims and limits a note; a blank note means "remove it". */
    fun cleanNote(text: String): String? =
        text.replace(Regex("\\s+"), " ").trim().take(NOTE_MAX).ifBlank { null }

    fun cleanName(text: String): String? = text.replace(Regex("\\s+"), " ").trim().take(NAME_MAX).ifBlank { null }

    /**
     * Chapters as cell ranges on a grid. A chapter that is still going ends at today's cell.
     * Parts outside the grid are cut off; a chapter wholly outside it is left out. Tones
     * alternate in start order so two chapters side by side never share a shade.
     */
    fun bands(birth: LocalDate, today: LocalDate, chapters: List<Chapter>, grid: LifeGrid): List<Band> =
        chapters.sortedWith(compareBy({ it.start }, { it.name })).mapNotNull { c ->
            val end = c.end ?: today
            if (end.isBefore(c.start)) return@mapNotNull null
            val first = LifeGrid.cellIndex(birth, maxOf(c.start, birth), grid.granularity).coerceAtLeast(0)
            val last = LifeGrid.cellIndex(birth, maxOf(end, birth), grid.granularity).coerceAtMost(grid.totalCells - 1)
            if (c.end != null && c.end.isBefore(birth)) return@mapNotNull null
            if (first > last) null else c to first..last
        }.mapIndexed { i, (c, cells) -> Band(c, cells, i % 2) }

    /** The chapter (or chapters) that hold [date]. */
    fun chaptersOn(date: LocalDate, chapters: List<Chapter>, today: LocalDate): List<Chapter> =
        chapters.filter { !date.isBefore(it.start) && !date.isAfter(it.end ?: today) }

    /**
     * A rough count of times left together with [person]: the years left to the person's own
     * horizon times how often they meet. It assumes nothing about the other person and is shown
     * as an estimate, never as a fact.
     */
    fun timesTogether(snapshot: LifeSnapshot, person: Person): Long =
        (snapshot.remainingDays / DAYS_PER_YEAR * person.frequency.perYear).roundToLong()

    /** The weekend days (Saturdays and Sundays) left to the horizon, for the "weekends" phrasing. */
    fun weekendsLeft(snapshot: LifeSnapshot): Long = ChronoUnit.WEEKS.between(snapshot.today, snapshot.horizonDate).coerceAtLeast(0)

    /** Which person the weekly nudge names: rotates week by week through those with the nudge on. */
    fun nudgeFor(people: List<Person>, weekNumber: Long): Person? {
        val list = people.filter { it.nudge }
        if (list.isEmpty()) return null
        return list[Math.floorMod(weekNumber, list.size.toLong()).toInt()]
    }

    /**
     * When the next weekly nudge to reach out is due: the next [day] at [time] strictly after
     * [now], in [now]'s zone. A time skipped by a clock change moves forward with the clock.
     */
    fun nextNudge(day: DayOfWeek, time: LocalTime, now: ZonedDateTime): ZonedDateTime {
        var date = now.toLocalDate()
        while (true) {
            if (date.dayOfWeek == day) {
                val at = ZonedDateTime.of(date, time, now.zone)
                if (at.isAfter(now)) return at
            }
            date = date.plusDays(1)
        }
    }

    /** A short, stable id for a new chapter or person. */
    fun newId(existing: Collection<String>, seed: Long): String {
        var n = seed
        while (true) {
            val id = java.lang.Long.toString(n and 0x7fffffffffffL, 36)
            if (id !in existing) return id
            n = n * 6364136223846793005L + 1442695040888963407L
        }
    }
}
