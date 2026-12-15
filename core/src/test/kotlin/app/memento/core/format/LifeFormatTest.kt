package app.memento.core.format

import app.memento.core.life.Age
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class LifeFormatTest {

    @Test
    fun percentHasOneDecimalAndNeverRoundsUpToHundred() {
        assertEquals("0.0", LifeFormat.percent(0))
        assertEquals("34.2", LifeFormat.percent(342))
        assertEquals("99.9", LifeFormat.percent(999))
        assertEquals("100", LifeFormat.percent(1000))
        assertEquals("100", LifeFormat.percent(1200))
        assertEquals("0.0", LifeFormat.percent(-5))
    }

    @Test
    fun groupingFollowsLocale() {
        assertEquals("18,234", LifeFormat.grouped(18234, Locale.US))
        assertEquals("18.234", LifeFormat.grouped(18234, Locale.GERMANY))
    }

    @Test
    fun ageForms() {
        assertEquals("29y 11m", LifeFormat.ageShort(Age(29, 11, 29)))
        assertEquals("3m 4d", LifeFormat.ageShort(Age(0, 3, 4)))
        assertEquals("0d", LifeFormat.ageShort(Age(0, 0, 0)))
        assertEquals("29 years, 11 months, 29 days", LifeFormat.ageLong(Age(29, 11, 29)))
        assertEquals("1 year, 1 day", LifeFormat.ageLong(Age(1, 0, 1)))
        assertEquals("0 days", LifeFormat.ageLong(Age(0, 0, 0)))
    }
}
