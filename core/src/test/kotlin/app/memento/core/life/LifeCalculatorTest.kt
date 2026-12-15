package app.memento.core.life

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LifeCalculatorTest {

    private fun d(s: String) = LocalDate.parse(s)
    private fun snap(birth: String, today: String, years: Int = 80, target: String? = null) =
        LifeCalculator.snapshot(LifeConfig(d(birth), years, target?.let(::d)), d(today))

    @Test fun `day of birth is day zero`() {
        val s = snap("2000-01-01", "2000-01-01")
        assertEquals(0, s.elapsedDays)
        assertEquals(0, s.elapsedWeeks)
        assertEquals(Age(0, 0, 0), s.age)
        assertEquals(0, s.percentTenths)
        assertFalse(s.isBirthday) // being born is not a birthday
    }

    @Test fun `elapsed days count leap days exactly`() {
        // 2000 and 2004 are leap years: 366 + 365 + 365 + 365 = 1461
        assertEquals(1461, snap("2000-01-01", "2004-01-01").elapsedDays)
        // 1900 is not a leap year, 2000 is (century rule)
        assertEquals(365, snap("1900-01-01", "1901-01-01", years = 120).elapsedDays)
        assertEquals(366, snap("2000-01-01", "2001-01-01").elapsedDays)
    }

    @Test fun `age changes exactly on the birthday, not the day before`() {
        assertEquals(Age(29, 11, 29), snap("1996-12-16", "2026-12-15").age)
        assertEquals(29, snap("1996-12-16", "2026-12-15").age.years)
        val onDay = snap("1996-12-16", "2026-12-16")
        assertEquals(Age(30, 0, 0), onDay.age)
        assertTrue(onDay.isBirthday)
    }

    @Test fun `leap day birthday turns a year older on 1 March in common years`() {
        val feb28 = snap("2000-02-29", "2001-02-28")
        assertEquals(0, feb28.age.years)
        assertFalse(feb28.isBirthday)
        val mar1 = snap("2000-02-29", "2001-03-01")
        assertEquals(1, mar1.age.years)
        assertTrue(mar1.isBirthday)
        val leap = snap("2000-02-29", "2004-02-29")
        assertEquals(Age(4, 0, 0), leap.age)
        assertTrue(leap.isBirthday)
    }

    @Test fun `leap day birthday horizon lands on 28 February`() {
        val s = snap("2000-02-29", "2020-01-01", years = 81)
        assertEquals(d("2081-02-28"), s.horizonDate)
    }

    @Test fun `remaining plus elapsed equals total while the horizon is ahead`() {
        var day = d("1990-05-17")
        val end = d("2070-05-17")
        while (day.isBefore(end)) {
            val s = snap("1990-05-17", day.toString())
            assertEquals(s.totalDays, s.elapsedDays + s.remainingDays)
            day = day.plusDays(97) // step through many dates, crossing many leap years
        }
    }

    @Test fun `percentage never rounds up to 100 while time remains`() {
        val s = snap("1946-01-01", "2025-12-31") // one day before an 80th birthday
        assertEquals(1, s.remainingDays)
        assertEquals(999, s.percentTenths)
        assertTrue(s.fraction < 1.0)
    }

    @Test fun `percentage is floored to one decimal`() {
        // 10000 of 29220 days = 34.223... %  -> 342 tenths
        val s = snap("2000-01-01", LocalDate.parse("2000-01-01").plusDays(10_000).toString())
        assertEquals(29220, s.totalDays)
        assertEquals(342, s.percentTenths)
    }

    @Test fun `on and past the horizon`() {
        val on = snap("1946-01-01", "2026-01-01")
        assertEquals(0, on.remainingDays)
        assertEquals(1000, on.percentTenths)
        assertTrue(on.isBeyondHorizon)
        assertEquals(0, on.daysBeyondHorizon)
        val past = snap("1940-01-01", "2026-01-11")
        assertEquals(0, past.remainingDays)
        assertEquals(1.0, past.fraction, 0.0)
        assertEquals(2202, past.daysBeyondHorizon) // 2020-01-01 -> 2026-01-11
    }

    @Test fun `custom target date replaces lifespan`() {
        val s = snap("2000-01-01", "2010-01-01", years = 80, target = "2050-06-15")
        assertEquals(d("2050-06-15"), s.horizonDate)
        assertEquals(d("2000-01-01").until(d("2050-06-15"), java.time.temporal.ChronoUnit.DAYS), s.totalDays)
    }

    @Test fun `months and weeks are complete units`() {
        val s = snap("2000-01-31", "2000-03-30")
        assertEquals(1, s.elapsedMonths) // 31 Jan -> 29 Feb is one month, 30 Mar is not yet two
        assertEquals(59, s.elapsedDays)
        assertEquals(8, s.elapsedWeeks)
        assertEquals((s.remainingDays) / 7, s.remainingWeeks)
    }

    @Test fun `state reports missing and invalid configuration`() {
        val today = d("2026-12-15")
        assertEquals(LifeState.NotConfigured, LifeCalculator.state(null, today))
        val future = LifeCalculator.state(LifeConfig(d("2027-01-01"), 80), today)
        assertEquals(LifeState.Invalid(setOf(ConfigProblem.BIRTH_DATE_IN_FUTURE)), future)
        val zero = LifeCalculator.state(LifeConfig(d("2000-01-01"), 0), today)
        assertEquals(LifeState.Invalid(setOf(ConfigProblem.LIFESPAN_OUT_OF_RANGE)), zero)
        val tooOld = LifeCalculator.state(LifeConfig(d("1850-01-01"), 80), today)
        assertTrue((tooOld as LifeState.Invalid).problems.contains(ConfigProblem.BIRTH_DATE_TOO_OLD))
        val badTarget = LifeCalculator.state(LifeConfig(d("2000-01-01"), 80, d("1999-01-01")), today)
        assertEquals(LifeState.Invalid(setOf(ConfigProblem.HORIZON_NOT_AFTER_BIRTH)), badTarget)
        val farTarget = LifeCalculator.state(LifeConfig(d("2000-01-01"), 80, d("2200-01-01")), today)
        assertEquals(LifeState.Invalid(setOf(ConfigProblem.HORIZON_TOO_FAR)), farTarget)
        assertTrue(LifeCalculator.state(LifeConfig(d("2026-12-15"), 80), today) is LifeState.Living)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `snapshot refuses an invalid configuration`() {
        LifeCalculator.snapshot(LifeConfig(d("2030-01-01"), 80), d("2026-01-01"))
    }
}
