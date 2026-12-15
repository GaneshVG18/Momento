package app.memento.core.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderPlannerTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private fun at(t: String, zone: ZoneId = ist): ZonedDateTime = LocalDateTime.parse(t).atZone(zone)
    private val morning = ReminderSlot.default(ReminderKind.MORNING)
    private val off = QuietHours()

    @Test fun `defaults match the product spec`() {
        assertEquals(LocalTime.of(8, 0), ReminderSlot.default(ReminderKind.MORNING).time)
        assertEquals(LocalTime.of(19, 30), ReminderSlot.default(ReminderKind.EVENING).time)
        assertEquals(LocalTime.of(2, 0), ReminderSlot.default(ReminderKind.LATE_NIGHT).time)
        assertFalse("late night must be opt-in", ReminderSlot.default(ReminderKind.LATE_NIGHT).enabled)
    }

    @Test fun `later today or tomorrow`() {
        assertEquals(at("2026-12-15T08:00"), ReminderPlanner.nextTrigger(morning, off, at("2026-12-15T07:59")))
        assertEquals(at("2026-12-16T08:00"), ReminderPlanner.nextTrigger(morning, off, at("2026-12-15T08:00")))
    }

    @Test fun `respects selected days`() {
        val weekdays = morning.copy(days = DayOfWeek.entries.take(5).toSet())
        // 2026-12-19 is a Saturday
        assertEquals(at("2026-12-21T08:00"), ReminderPlanner.nextTrigger(weekdays, off, at("2026-12-19T09:00")))
        assertNull(ReminderPlanner.nextTrigger(morning.copy(days = emptySet()), off, at("2026-12-19T09:00")))
        assertNull(ReminderPlanner.nextTrigger(morning.copy(enabled = false), off, at("2026-12-19T09:00")))
    }

    @Test fun `quiet hours across midnight`() {
        val q = QuietHours(true, LocalTime.of(22, 0), LocalTime.of(7, 0))
        assertTrue(LocalTime.of(23, 0) in q)
        assertTrue(LocalTime.of(2, 0) in q)
        assertFalse(LocalTime.of(7, 0) in q)
        assertFalse(LocalTime.of(21, 59) in q)
        val late = ReminderSlot.default(ReminderKind.LATE_NIGHT).copy(enabled = true)
        assertNull(ReminderPlanner.nextTrigger(late, q, at("2026-12-15T12:00")))
        assertEquals(at("2026-12-16T02:00"), ReminderPlanner.nextTrigger(late, off, at("2026-12-15T12:00")))
        assertFalse(LocalTime.of(3, 0) in QuietHours(true, LocalTime.of(5, 0), LocalTime.of(5, 0)))
    }

    @Test fun `DST gap moves forward, overlap uses first occurrence`() {
        val berlin = ZoneId.of("Europe/Berlin")
        val late = ReminderSlot(ReminderKind.LATE_NIGHT, true, LocalTime.of(2, 30), DayOfWeek.entries.toSet())
        // 2027-03-28 02:00 -> 03:00 in Berlin
        val spring = ReminderPlanner.nextTrigger(late, off, at("2027-03-27T12:00", berlin))!!
        assertEquals(LocalDateTime.parse("2027-03-28T03:30"), spring.toLocalDateTime())
        // 2027-10-31 03:00 -> 02:00, 02:30 happens twice
        val autumn = ReminderPlanner.nextTrigger(late, off, at("2027-10-30T12:00", berlin))!!
        assertEquals(LocalDateTime.parse("2027-10-31T02:30"), autumn.toLocalDateTime())
        assertEquals(2 * 3600, autumn.offset.totalSeconds)
    }

    @Test fun `time zone change reschedules to local wall time`() {
        val ny = ZoneId.of("America/New_York")
        val now = at("2026-12-15T07:00").withZoneSameInstant(ny) // 20:30 previous day in New York
        val next = ReminderPlanner.nextTrigger(morning, off, now)!!
        assertEquals(LocalDateTime.parse("2026-12-15T08:00"), next.toLocalDateTime())
        assertEquals(ny, next.zone)
    }

    @Test fun `snooze`() {
        assertEquals(at("2026-12-15T09:00"), ReminderPlanner.snoozeTrigger(at("2026-12-15T08:00"), 60, off))
        val q = QuietHours(true, LocalTime.of(22, 0), LocalTime.of(7, 0))
        assertNull(ReminderPlanner.snoozeTrigger(at("2026-12-15T21:30"), 60, q))
    }

    @Test fun `duplicates and stale deliveries are skipped`() {
        val scheduled = at("2026-12-15T08:00")
        assertTrue(ReminderPlanner.shouldDeliver(scheduled, scheduled.plusMinutes(9).toInstant(), LocalDate.parse("2026-12-14")))
        assertFalse(ReminderPlanner.shouldDeliver(scheduled, scheduled.plusMinutes(9).toInstant(), LocalDate.parse("2026-12-15")))
        assertFalse(ReminderPlanner.shouldDeliver(scheduled, scheduled.plusHours(3).toInstant(), null))
        assertTrue(ReminderPlanner.shouldDeliver(scheduled, scheduled.plusHours(2).toInstant(), null))
    }
}
