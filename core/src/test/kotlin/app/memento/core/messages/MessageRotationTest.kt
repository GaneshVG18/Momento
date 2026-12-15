package app.memento.core.messages

import app.memento.core.life.DayPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class MessageRotationTest {

    private val pool = MessageLibrary.all.filter { it.category == MessageCategory.MORNING }

    @Test fun `library ids are unique and texts are short`() {
        val ids = MessageLibrary.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(MessageLibrary.all.all { it.text.length <= 90 })
        assertTrue(MessageLibrary.all.all { it.text == it.text.trim() && it.text.isNotEmpty() })
        MessageCategory.entries.forEach { c -> assertTrue("$c is empty", MessageLibrary.all.count { it.category == c } >= 5) }
    }

    @Test fun `same day gives the same message`() {
        val a = MessageRotation.pick(pool, 20_000, 42, Surface.WIDGET)
        val b = MessageRotation.pick(pool, 20_000, 42, Surface.WIDGET)
        assertEquals(a, b)
    }

    @Test fun `every message appears exactly once per cycle`() {
        val n = pool.size
        for (cycle in 0L until 20L) {
            val start = cycle * n
            val shown = (start until start + n).map { MessageRotation.pick(pool, it, 7, Surface.WIDGET).id }
            assertEquals(pool.map { it.id }.toSet(), shown.toSet())
        }
    }

    @Test fun `no message repeats on consecutive days, across cycle boundaries too`() {
        for (salt in listOf(0L, 1L, 99L, -5L)) {
            var previous = MessageRotation.pick(pool, 0, salt, Surface.NOTIFICATION)
            for (day in 1L..2_000L) {
                val next = MessageRotation.pick(pool, day, salt, Surface.NOTIFICATION)
                assertNotEquals("day $day salt $salt", previous, next)
                previous = next
            }
        }
    }

    @Test fun `different installs and surfaces see different orders`() {
        val a = (0L until pool.size).map { MessageRotation.pick(pool, it, 1, Surface.WIDGET) }
        val b = (0L until pool.size).map { MessageRotation.pick(pool, it, 2, Surface.WIDGET) }
        val c = (0L until pool.size).map { MessageRotation.pick(pool, it, 1, Surface.NOTIFICATION) }
        assertNotEquals(a, b)
        assertNotEquals(a, c)
    }

    @Test fun `negative day indices work`() {
        MessageRotation.pick(pool, -1, 0, Surface.HOME)
    }

    @Test fun `pool order does not depend on list order`() {
        assertEquals(
            MessageRotation.pick(pool, 123, 5, Surface.WIDGET),
            MessageRotation.pick(pool.reversed(), 123, 5, Surface.WIDGET),
        )
    }

    @Test fun `night after midnight belongs to the previous evening`() {
        assertEquals(LocalDate.parse("2026-12-15"), MessagePools.rotationDate(LocalDateTime.parse("2026-12-16T01:30")))
        assertEquals(LocalDate.parse("2026-12-16"), MessagePools.rotationDate(LocalDateTime.parse("2026-12-16T05:00")))
        assertEquals(
            MessagePools.messageAt(LocalDateTime.parse("2026-12-15T23:00"), 3, Surface.WIDGET),
            MessagePools.messageAt(LocalDateTime.parse("2026-12-16T01:30"), 3, Surface.WIDGET),
        )
    }

    @Test fun `day parts draw from fitting categories`() {
        val night = MessagePools.messageAt(LocalDateTime.parse("2026-12-15T23:00"), 3, Surface.WIDGET)
        assertEquals(MessageCategory.LATE_NIGHT, night.category)
        assertTrue(MessagePools.forDayPart(DayPart.MORNING).none { it.category == MessageCategory.LATE_NIGHT })
    }

    @Test fun `favourites only uses favourites and falls back when there are none`() {
        val fav = setOf("growth-01", "time-03")
        repeat(30) { d ->
            val m = MessagePools.messageAt(LocalDateTime.parse("2026-12-15T09:00").plusDays(d.toLong()), 3, Surface.WIDGET, true, fav)
            assertTrue(m.id in fav)
        }
        val fallback = MessagePools.messageAt(LocalDateTime.parse("2026-12-15T09:00"), 3, Surface.WIDGET, true, emptySet())
        assertTrue(fallback in MessagePools.forDayPart(DayPart.MORNING))
    }
}
