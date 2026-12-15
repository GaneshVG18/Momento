package app.memento.core.settings

import app.memento.core.life.Granularity
import app.memento.core.life.LifeConfig
import app.memento.core.schedule.QuietHours
import app.memento.core.schedule.ReminderKind
import app.memento.core.schedule.ReminderSlot
import app.memento.core.story.Chapter
import app.memento.core.story.Frequency
import app.memento.core.story.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class SettingsCodecTest {

    private val full = MementoSettings(
        life = LifeConfig(LocalDate.parse("1996-12-16"), 84, LocalDate.parse("2080-01-01")),
        granularity = Granularity.MONTHS,
        theme = ThemeMode.BLACK,
        accent = Accent.MONO,
        notificationsEnabled = true,
        slots = mapOf(
            ReminderKind.MORNING to ReminderSlot(ReminderKind.MORNING, true, LocalTime.of(6, 45), setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
            ReminderKind.EVENING to ReminderSlot.default(ReminderKind.EVENING).copy(enabled = false),
            ReminderKind.LATE_NIGHT to ReminderSlot.default(ReminderKind.LATE_NIGHT).copy(enabled = true),
        ),
        quietHours = QuietHours(true, LocalTime.of(23, 0), LocalTime.of(6, 0)),
        snoozeMinutes = 30,
        favourites = setOf("time-01", "evening-03"),
        widgetFavouritesOnly = true,
        installSalt = -1234567890123L,
        weekNotes = mapOf(LocalDate.parse("2014-07-01") to "First day at college. Rain, and a \"new\" friend: Shiva."),
        chapters = listOf(
            Chapter("a1", "College", LocalDate.parse("2014-07-01"), LocalDate.parse("2018-05-30")),
            Chapter("b2", "Synacor", LocalDate.parse("2025-07-02"), null),
        ),
        people = listOf(Person("p1", "Amma", Frequency.MONTHLY, nudge = true), Person("p2", "Vijju", Frequency.WEEKLY)),
        peopleNudgeDay = DayOfWeek.SATURDAY,
        peopleNudgeTime = LocalTime.of(10, 30),
    )

    @Test fun `round trip keeps everything`() {
        val r = SettingsCodec.decode(SettingsCodec.encode(full), 0) as SettingsCodec.DecodeResult.Ok
        assertEquals(full, r.settings)
        assertTrue(r.skippedFields.isEmpty())
    }

    @Test fun `round trip of a fresh install`() {
        val fresh = MementoSettings(installSalt = 5)
        assertEquals(fresh, (SettingsCodec.decode(SettingsCodec.encode(fresh), 0) as SettingsCodec.DecodeResult.Ok).settings)
    }

    @Test fun `rejects non json and foreign json`() {
        assertTrue(SettingsCodec.decode("hello", 0) is SettingsCodec.DecodeResult.Rejected)
        assertTrue(SettingsCodec.decode("{\"a\": 1}", 0) is SettingsCodec.DecodeResult.Rejected)
        assertTrue(SettingsCodec.decode("{\"format\": \"memento-settings\"", 0) is SettingsCodec.DecodeResult.Rejected)
    }

    @Test fun `bad fields fall back to defaults and are reported`() {
        val text = """{"format":"memento-settings","version":9,"theme":"NEON","snoozeMinutes":7,
            "life":{"birthDate":"not a date","lifespanYears":80},"futureField":[1,2,{"x":null}],
            "favourites":["a\"b","c"],"installSalt":"x"}"""
        val r = SettingsCodec.decode(text, 77) as SettingsCodec.DecodeResult.Ok
        assertEquals(ThemeMode.SYSTEM, r.settings.theme)
        assertEquals(60, r.settings.snoozeMinutes)
        assertEquals(null, r.settings.life)
        assertEquals(setOf("a\"b", "c"), r.settings.favourites)
        assertEquals(77, r.settings.installSalt)
        assertEquals(setOf("theme", "snoozeMinutes", "life", "installSalt"), r.skippedFields.toSet())
    }

    @Test fun `json escapes survive`() {
        val v = Json.parse(Json.write(mapOf("s" to "line\nbreak \"quoted\" \\ \u0001 ✓")))
        assertEquals("line\nbreak \"quoted\" \\ \u0001 ✓", (v as Map<*, *>)["s"])
    }

    @Test fun `a damaged note or chapter is dropped without losing the others`() {
        val text = SettingsCodec.encode(full)
            .replace("\"week\": \"2014-07-01\"", "\"week\": \"not-a-date\"")
            .replace("\"start\": \"2025-07-02\"", "\"start\": 5")
        val r = SettingsCodec.decode(text, 0) as SettingsCodec.DecodeResult.Ok
        assertTrue(r.settings.weekNotes.isEmpty())
        assertEquals(listOf("a1"), r.settings.chapters.map { it.id })
        assertEquals(2, r.settings.people.size)
    }
}
