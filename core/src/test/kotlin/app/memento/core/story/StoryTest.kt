package app.memento.core.story

import app.memento.core.life.Granularity
import app.memento.core.life.LifeCalculator
import app.memento.core.life.LifeConfig
import app.memento.core.life.LifeGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StoryTest {

    private fun d(s: String) = LocalDate.parse(s)
    private val birth = d("1996-12-16")
    private val today = d("2026-12-15")
    private val snapshot = LifeCalculator.snapshot(LifeConfig(birth, 80), today)

    @Test fun `week start and end round trip with the grid's week index`() {
        for (i in listOf(0, 1, 51, 52, 1565, 80 * 52 - 1)) {
            assertEquals(i, Story.weekIndex(birth, Story.weekStart(birth, i)))
            assertEquals(i, Story.weekIndex(birth, Story.weekEnd(birth, i)))
            assertEquals(Story.weekEnd(birth, i).plusDays(1), Story.weekStart(birth, i + 1))
        }
    }

    @Test fun `a note follows its date when the birth date is corrected`() {
        val notes = mapOf(d("2014-07-01") to "College")
        val before = Story.notesByWeek(birth, notes).keys.single()
        val after = Story.notesByWeek(d("1996-12-20"), notes).keys.single()
        assertEquals(Story.weekIndex(birth, d("2014-07-01")), before)
        assertEquals(Story.weekIndex(d("1996-12-20"), d("2014-07-01")), after)
    }

    @Test fun `notes are trimmed, one line, and limited`() {
        assertEquals("a b", Story.cleanNote("  a \n b  "))
        assertNull(Story.cleanNote("   "))
        assertEquals(Story.NOTE_MAX, Story.cleanNote("x".repeat(500))!!.length)
    }

    @Test fun `chapters become bands with alternating tones, an open one ends today`() {
        val grid = LifeGrid.of(snapshot, Granularity.WEEKS)
        val bands = Story.bands(
            birth, today,
            listOf(
                Chapter("2", "Synacor", d("2025-07-02")),
                Chapter("1", "College", d("2014-07-01"), d("2018-05-30")),
                Chapter("3", "Before birth", d("1990-01-01"), d("1995-01-01")),
            ),
            grid,
        )
        assertEquals(listOf("College", "Synacor"), bands.map { it.chapter.name })
        assertEquals(listOf(0, 1), bands.map { it.tone })
        assertEquals(grid.currentIndex, bands[1].cells.last)
        assertEquals(Story.weekIndex(birth, d("2014-07-01")), bands[0].cells.first)
    }

    @Test fun `times together is the years left times how often`() {
        // About 50 years left: monthly is about 600 times, yearly about 50.
        val monthly = Story.timesTogether(snapshot, Person("a", "Amma", Frequency.MONTHLY))
        val yearly = Story.timesTogether(snapshot, Person("b", "Shiva", Frequency.YEARLY))
        assertTrue(monthly in 595..605)
        assertTrue(yearly in 49..51)
    }

    @Test fun `the nudge rotates through people who have it on`() {
        val people = listOf(Person("a", "A", Frequency.WEEKLY, true), Person("b", "B", Frequency.WEEKLY), Person("c", "C", Frequency.WEEKLY, true))
        assertEquals("A", Story.nudgeFor(people, 0)!!.name)
        assertEquals("C", Story.nudgeFor(people, 1)!!.name)
        assertEquals("A", Story.nudgeFor(people, 2)!!.name)
        assertNull(Story.nudgeFor(people.map { it.copy(nudge = false) }, 3))
    }

    @Test fun `a tap on a months grid opens that month's first week`() {
        val w = Story.firstWeekOfCell(birth, 24, Granularity.MONTHS)
        assertEquals(Story.weekIndex(birth, birth.plusMonths(24)), w)
        assertEquals(52 * 3, Story.firstWeekOfCell(birth, 3, Granularity.YEARS))
    }

    @Test
    fun `the nudge comes on the next chosen day, never today once its time has passed`() {
        val zone = java.time.ZoneId.of("Asia/Kolkata")
        // Tuesday 15 December 2026.
        val tuesday = java.time.ZonedDateTime.of(2026, 12, 15, 9, 0, 0, 0, zone)
        val sundayEleven = Story.nextNudge(java.time.DayOfWeek.SUNDAY, java.time.LocalTime.of(11, 0), tuesday)
        assertEquals(java.time.LocalDate.of(2026, 12, 20), sundayEleven.toLocalDate())
        assertEquals(11, sundayEleven.hour)
        val sundayNoon = tuesday.plusDays(5).withHour(12)
        assertEquals(
            java.time.LocalDate.of(2026, 12, 27),
            Story.nextNudge(java.time.DayOfWeek.SUNDAY, java.time.LocalTime.of(11, 0), sundayNoon).toLocalDate(),
        )
        val sundayTen = tuesday.plusDays(5).withHour(10)
        assertEquals(
            java.time.LocalDate.of(2026, 12, 20),
            Story.nextNudge(java.time.DayOfWeek.SUNDAY, java.time.LocalTime.of(11, 0), sundayTen).toLocalDate(),
        )
    }

    @Test
    fun `writing a week replaces its old line and a blank line removes it`() {
        val birth = LocalDate.of(1996, 12, 16)
        val index = Story.weekIndex(birth, LocalDate.of(2014, 7, 3))
        val first = Story.withNote(emptyMap(), birth, index, "  First   day at college ")
        assertEquals(mapOf(Story.weekStart(birth, index) to "First day at college"), first)
        val midWeek = mapOf(LocalDate.of(2014, 7, 4) to "old", LocalDate.of(2020, 1, 1) to "other")
        val replaced = Story.withNote(midWeek, birth, index, "new")
        assertEquals("new", replaced[Story.weekStart(birth, index)])
        assertEquals(2, replaced.size)
        assertEquals(mapOf(LocalDate.of(2020, 1, 1) to "other"), Story.withNote(midWeek, birth, index, "   "))
    }
}
