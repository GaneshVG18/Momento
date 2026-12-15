package app.memento.core.life

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Converting real time into the calendar day the person is living in.
 *
 * MEMENTO's day changes at local midnight in the device's current time zone. If the person
 * flies across time zones the "today" follows them, which is what a calendar on their wall
 * would do.
 */
object TimeBoundaries {

    fun today(now: Instant, zone: ZoneId): LocalDate = now.atZone(zone).toLocalDate()

    /**
     * The first instant of the next calendar day in [zone]. Uses [LocalDate.atStartOfDay] with a
     * zone, so a day that has no 00:00 (a DST gap at midnight) starts at the first valid time.
     */
    fun nextDayStart(now: Instant, zone: ZoneId): ZonedDateTime =
        today(now, zone).plusDays(1).atStartOfDay(zone)

    /** The next boundary at which a day part changes, or the next midnight, whichever is first. */
    fun nextRefresh(now: Instant, zone: ZoneId): ZonedDateTime {
        val local = now.atZone(zone)
        val date = local.toLocalDate()
        val candidates = DayPart.entries.map { it.start }.sorted()
            .map { ZonedDateTime.of(date, it, zone) }
            .filter { it.toInstant().isAfter(now) }
        return candidates.firstOrNull() ?: nextDayStart(now, zone)
    }
}

/**
 * Coarse parts of the day used to choose the tone of the widget's message. They are based only
 * on the clock; MEMENTO never tries to infer whether the person is awake.
 */
enum class DayPart(val start: LocalTime) {
    MORNING(LocalTime.of(5, 0)),
    DAY(LocalTime.of(12, 0)),
    EVENING(LocalTime.of(17, 0)),
    NIGHT(LocalTime.of(22, 0));

    companion object {
        fun of(time: LocalTime): DayPart = when {
            time < MORNING.start -> NIGHT
            time < DAY.start -> MORNING
            time < EVENING.start -> DAY
            time < NIGHT.start -> EVENING
            else -> NIGHT
        }
    }
}
