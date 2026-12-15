package app.memento.core.format

import app.memento.core.life.Age
import java.text.NumberFormat
import java.util.Locale

/**
 * How numbers read in MEMENTO. One decimal place at most for the percentage: anything finer
 * would suggest a precision that a guess about a lifespan does not have.
 */
object LifeFormat {

    /** "34.2" for 342 tenths, "100" at the horizon, "0" on day zero. */
    fun percent(tenths: Int): String {
        val clamped = tenths.coerceIn(0, 1000)
        if (clamped == 1000) return "100"
        return "${clamped / 10}.${clamped % 10}"
    }

    fun grouped(value: Long, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getIntegerInstance(locale).format(value)

    /** "29y 11m". Days are left out because the short form lives on small surfaces. */
    fun ageShort(age: Age): String = when {
        age.years == 0 && age.months == 0 -> "${age.days}d"
        age.years == 0 -> "${age.months}m ${age.days}d"
        else -> "${age.years}y ${age.months}m"
    }

    /** "29 years, 11 months, 29 days", leaving out zero parts except when everything is zero. */
    fun ageLong(age: Age): String {
        val parts = buildList {
            if (age.years > 0) add(plural(age.years, "year"))
            if (age.months > 0) add(plural(age.months, "month"))
            if (age.days > 0 || isEmpty()) add(plural(age.days, "day"))
        }
        return parts.joinToString(", ")
    }

    fun plural(n: Int, unit: String): String = if (n == 1) "1 $unit" else "$n ${unit}s"

    fun plural(n: Long, unit: String, locale: Locale = Locale.getDefault()): String =
        if (n == 1L) "1 $unit" else "${grouped(n, locale)} ${unit}s"
}
