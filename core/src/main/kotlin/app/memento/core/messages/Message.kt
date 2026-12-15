package app.memento.core.messages

import app.memento.core.life.DayPart
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

/** Themes of the message library. Each message belongs to exactly one. */
enum class MessageCategory(val title: String) {
    MORNING("Morning"),
    EVENING("Evening"),
    LATE_NIGHT("Late night"),
    TIME("Time"),
    GRATITUDE("Gratitude"),
    EXPERIENCES("Experiences"),
    RELATIONSHIPS("People"),
    COURAGE("Courage"),
    SOLITUDE("Solitude"),
    CURIOSITY("Curiosity"),
    GROWTH("Growth"),
}

/**
 * One line of text. [id] is stable across releases and is what favourites store, so a typo fix
 * in [text] never loses a favourite. Ids are never reused for different text.
 */
data class Message(val id: String, val category: MessageCategory, val text: String)

/** Where a message is being shown. Each surface rotates independently. */
enum class Surface(internal val salt: Long) {
    WIDGET(0x57_49_44L),
    NOTIFICATION(0x4E_4F_54L),
    HOME(0x48_4F_4DL),
}

/**
 * Deterministic message rotation.
 *
 * For a pool of `n` messages, days are grouped into cycles of `n` days. Each cycle shows every
 * message exactly once, in an order shuffled by a seed derived from the cycle number, the
 * surface and the installation's own salt. So:
 *  - the same day always gives the same message (restarting the app changes nothing),
 *  - no message repeats within a cycle,
 *  - the last message of one cycle is never the first of the next (for pools of 3 or more),
 *  - two installations see different orders.
 */
object MessageRotation {

    fun pick(pool: List<Message>, dayIndex: Long, installSalt: Long, surface: Surface): Message {
        require(pool.isNotEmpty()) { "Message pool is empty" }
        val ordered = pool.sortedBy { it.id }
        val n = ordered.size
        val cycle = Math.floorDiv(dayIndex, n.toLong())
        val position = Math.floorMod(dayIndex, n.toLong()).toInt()
        return order(ordered, cycle, installSalt, surface)[position]
    }

    internal fun order(ordered: List<Message>, cycle: Long, salt: Long, surface: Surface): List<Message> {
        val shuffled = rawOrder(ordered, cycle, salt, surface).toMutableList()
        if (shuffled.size >= 3) {
            val previousLast = rawOrder(ordered, cycle - 1, salt, surface).last()
            if (shuffled.first() == previousLast) {
                shuffled[0] = shuffled[1].also { shuffled[1] = shuffled[0] }
            }
        }
        return shuffled
    }

    private fun rawOrder(ordered: List<Message>, cycle: Long, salt: Long, surface: Surface): List<Message> =
        ordered.shuffled(Random(mix(cycle, salt, surface.salt)))

    /** SplitMix64-style mixing so neighbouring cycles get unrelated seeds. */
    private fun mix(vararg values: Long): Long {
        var h = 0x9E3779B97F4A7C15uL.toLong()
        for (v in values) {
            h = (h xor v) * -0x40a7b892e31b1a47L
            h = h xor (h ushr 31)
        }
        return h
    }
}

/** Which categories fit each part of the day on the widget and home screen. */
object MessagePools {

    fun forDayPart(part: DayPart, library: List<Message> = MessageLibrary.all): List<Message> {
        val categories = when (part) {
            DayPart.MORNING -> setOf(MessageCategory.MORNING, MessageCategory.COURAGE, MessageCategory.CURIOSITY)
            DayPart.DAY -> setOf(
                MessageCategory.TIME, MessageCategory.EXPERIENCES, MessageCategory.RELATIONSHIPS,
                MessageCategory.CURIOSITY, MessageCategory.GROWTH,
            )
            DayPart.EVENING -> setOf(
                MessageCategory.EVENING, MessageCategory.GRATITUDE,
                MessageCategory.RELATIONSHIPS, MessageCategory.SOLITUDE,
            )
            DayPart.NIGHT -> setOf(MessageCategory.LATE_NIGHT)
        }
        return library.filter { it.category in categories }
    }

    fun forCategory(category: MessageCategory, library: List<Message> = MessageLibrary.all): List<Message> =
        library.filter { it.category == category }

    /**
     * The calendar date a moment "belongs to" for rotation. The night part runs past midnight,
     * so 01:30 still belongs to the previous evening's date and shows the same message.
     */
    fun rotationDate(moment: LocalDateTime): LocalDate {
        val part = DayPart.of(moment.toLocalTime())
        return if (part == DayPart.NIGHT && moment.toLocalTime() < DayPart.MORNING.start) {
            moment.toLocalDate().minusDays(1)
        } else {
            moment.toLocalDate()
        }
    }

    /** The message for a surface at a local moment. Favourites-only falls back to all when empty. */
    fun messageAt(
        moment: LocalDateTime,
        installSalt: Long,
        surface: Surface,
        favouritesOnly: Boolean = false,
        favourites: Set<String> = emptySet(),
        library: List<Message> = MessageLibrary.all,
    ): Message {
        val part = DayPart.of(moment.toLocalTime())
        val base = forDayPart(part, library)
        val pool = if (favouritesOnly) {
            library.filter { it.id in favourites }.ifEmpty { base }
        } else {
            base
        }
        val day = rotationDate(moment).toEpochDay()
        return MessageRotation.pick(pool, day, installSalt + part.ordinal, surface)
    }
}
