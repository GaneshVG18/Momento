package app.memento

import app.memento.core.schedule.ReminderKind
import app.memento.ui.reminders.daysPhrase
import app.memento.ui.reminders.formatTime
import app.memento.ui.reminders.kindForNow
import app.memento.ui.settings.reminderSummary
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.Locale

class ReminderTextTest {

    @Test
    fun daysPhrases() {
        assertEquals("Every day", daysPhrase(DayOfWeek.entries.toSet(), Locale.UK))
        assertEquals("Weekdays", daysPhrase(DayOfWeek.entries.toSet() - DayOfWeek.SATURDAY - DayOfWeek.SUNDAY, Locale.UK))
        assertEquals("Weekends", daysPhrase(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), Locale.UK))
        assertEquals("No days", daysPhrase(emptySet(), Locale.UK))
        assertEquals("Mon, Wed", daysPhrase(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY), Locale.UK))
    }

    @Test
    fun timesFollowTheClockSetting() {
        assertEquals("19:30", formatTime(LocalTime.of(19, 30), is24Hour = true))
        assertEquals("08:00", formatTime(LocalTime.of(8, 0), is24Hour = true))
    }

    @Test
    fun previewPicksTheKindForTheHour() {
        assertEquals(ReminderKind.MORNING, kindForNow(LocalTime.of(7, 0)))
        assertEquals(ReminderKind.EVENING, kindForNow(LocalTime.of(18, 0)))
        assertEquals(ReminderKind.LATE_NIGHT, kindForNow(LocalTime.of(1, 0)))
    }

    @Test
    fun settingsSummary() {
        assertEquals("Off", reminderSummary(Fixtures.settings()))
        val on = Fixtures.settings().copy(notificationsEnabled = true)
        assertEquals("Morning 08:00, Evening 19:30", reminderSummary(on, is24Hour = true))
    }
}
