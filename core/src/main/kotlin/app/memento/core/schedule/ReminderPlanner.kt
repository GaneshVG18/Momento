package app.memento.core.schedule

import app.memento.core.messages.MessageCategory
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** The three kinds of reminder MEMENTO can send. */
enum class ReminderKind(
    val category: MessageCategory,
    val defaultTime: LocalTime,
    /** Late night is opt-in: off until the person turns it on. */
    val enabledByDefault: Boolean,
) {
    MORNING(MessageCategory.MORNING, LocalTime.of(8, 0), true),
    EVENING(MessageCategory.EVENING, LocalTime.of(19, 30), true),
    LATE_NIGHT(MessageCategory.LATE_NIGHT, LocalTime.of(2, 0), false),
}

/** One reminder's schedule. */
data class ReminderSlot(
    val kind: ReminderKind,
    val enabled: Boolean,
    val time: LocalTime,
    val days: Set<DayOfWeek>,
) {
    companion object {
        fun default(kind: ReminderKind) =
            ReminderSlot(kind, kind.enabledByDefault, kind.defaultTime, DayOfWeek.entries.toSet())
    }
}

/**
 * A daily window in which nothing is sent. [start] is inclusive and [end] exclusive.
 * A window may cross midnight (22:00 to 07:00). Equal start and end means an empty window.
 */
data class QuietHours(
    val enabled: Boolean = false,
    val start: LocalTime = LocalTime.of(22, 0),
    val end: LocalTime = LocalTime.of(7, 0),
) {
    operator fun contains(time: LocalTime): Boolean {
        if (!enabled || start == end) return false
        return if (start < end) time >= start && time < end else time >= start || time < end
    }
}

/**
 * Pure scheduling rules. The Android layer turns the returned times into inexact alarms; it never
 * promises the exact minute, because Android batches and delays inexact alarms (Doze, battery
 * optimisation).
 */
object ReminderPlanner {

    /** A delivery this late is stale (a morning note at 3 pm), so it is skipped. */
    val STALE_AFTER: Duration = Duration.ofHours(2)

    /** How far ahead to look for an allowed day. One week covers every day-of-week set. */
    private const val SEARCH_DAYS = 8L

    /**
     * The next time strictly after [now] at which [slot] should fire, or null if it never can
     * (disabled, no days selected, or always inside quiet hours).
     *
     * Times that fall in a daylight-saving gap move forward by the gap (02:30 becomes 03:30);
     * times that occur twice in an overlap use the first occurrence.
     */
    fun nextTrigger(slot: ReminderSlot, quiet: QuietHours, now: ZonedDateTime): ZonedDateTime? {
        if (!slot.enabled || slot.days.isEmpty()) return null
        if (slot.time in quiet) return null
        val zone = now.zone
        val startDate = now.toLocalDate()
        for (offset in 0..SEARCH_DAYS) {
            val date = startDate.plusDays(offset)
            if (date.dayOfWeek !in slot.days) continue
            val candidate = ZonedDateTime.of(date, slot.time, zone)
            if (candidate.isAfter(now)) return candidate
        }
        return null
    }

    /** When a postponed reminder comes back, or null if that lands in quiet hours. */
    fun snoozeTrigger(now: ZonedDateTime, minutes: Int, quiet: QuietHours): ZonedDateTime? {
        require(minutes > 0) { "Snooze must be positive" }
        val at = now.plusMinutes(minutes.toLong())
        return if (at.toLocalTime() in quiet) null else at
    }

    /**
     * Whether an alarm that arrived at [deliveredAt] for [scheduledFor] should be shown.
     * Skips it when the same kind was already shown for that local date (duplicate alarms after
     * a reboot or time change) or when it arrives too late to make sense.
     */
    fun shouldDeliver(
        scheduledFor: ZonedDateTime,
        deliveredAt: Instant,
        lastDeliveredDate: LocalDate?,
    ): Boolean {
        val date = scheduledFor.toLocalDate()
        if (lastDeliveredDate != null && !date.isAfter(lastDeliveredDate)) return false
        val lateBy = Duration.between(scheduledFor.toInstant(), deliveredAt)
        return lateBy <= STALE_AFTER
    }
}
