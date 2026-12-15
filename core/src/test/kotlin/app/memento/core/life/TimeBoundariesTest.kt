package app.memento.core.life

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class TimeBoundariesTest {

    @Test fun `today follows the device zone`() {
        val instant = Instant.parse("2026-12-15T20:00:00Z")
        assertEquals(LocalDate.parse("2026-12-16"), TimeBoundaries.today(instant, ZoneId.of("Asia/Kolkata"))) // 01:30 IST
        assertEquals(LocalDate.parse("2026-12-15"), TimeBoundaries.today(instant, ZoneId.of("America/New_York")))
    }

    @Test fun `crossing time zones can move the age by a day`() {
        val instant = Instant.parse("2026-12-15T20:00:00Z")
        val config = LifeConfig(LocalDate.parse("1996-12-16"), 80)
        val india = LifeCalculator.snapshot(config, TimeBoundaries.today(instant, ZoneId.of("Asia/Kolkata")))
        val newYork = LifeCalculator.snapshot(config, TimeBoundaries.today(instant, ZoneId.of("America/New_York")))
        assertEquals(30, india.age.years)
        assertEquals(29, newYork.age.years)
    }

    @Test fun `next day start handles a midnight DST gap`() {
        // Brazil skipped 00:00-01:00 on 2018-11-04 in America/Sao_Paulo
        val zone = ZoneId.of("America/Sao_Paulo")
        val now = LocalDateTime.parse("2018-11-03T23:30").atZone(zone).toInstant()
        val next = TimeBoundaries.nextDayStart(now, zone)
        assertEquals(LocalDate.parse("2018-11-04"), next.toLocalDate())
        assertEquals(LocalTime.of(1, 0), next.toLocalTime())
    }

    @Test fun `next refresh is the next day part boundary`() {
        val zone = ZoneId.of("Asia/Kolkata")
        fun at(t: String) = LocalDateTime.parse(t).atZone(zone).toInstant()
        assertEquals(LocalTime.of(12, 0), TimeBoundaries.nextRefresh(at("2026-12-15T09:00"), zone).toLocalTime())
        assertEquals(LocalTime.of(22, 0), TimeBoundaries.nextRefresh(at("2026-12-15T17:00"), zone).toLocalTime())
        val afterLast = TimeBoundaries.nextRefresh(at("2026-12-15T23:00"), zone)
        assertEquals(LocalDateTime.parse("2026-12-16T00:00"), afterLast.toLocalDateTime())
        assertEquals(LocalTime.of(5, 0), TimeBoundaries.nextRefresh(at("2026-12-16T00:00"), zone).toLocalTime())
    }

    @Test fun `day parts`() {
        assertEquals(DayPart.NIGHT, DayPart.of(LocalTime.of(4, 59)))
        assertEquals(DayPart.MORNING, DayPart.of(LocalTime.of(5, 0)))
        assertEquals(DayPart.DAY, DayPart.of(LocalTime.of(12, 0)))
        assertEquals(DayPart.EVENING, DayPart.of(LocalTime.of(21, 59)))
        assertEquals(DayPart.NIGHT, DayPart.of(LocalTime.of(22, 0)))
    }
}
