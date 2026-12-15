package app.memento.core.life

import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

/** A person's age as whole calendar units, e.g. 29 years, 4 months, 11 days. */
data class Age(val years: Int, val months: Int, val days: Int)

/**
 * Everything MEMENTO shows about a life, computed for one calendar day.
 *
 * All counts are whole units that have fully passed. Nothing is rounded up, so the
 * percentage can never reach 100 % while estimated time remains.
 */
data class LifeSnapshot(
    val today: LocalDate,
    val birthDate: LocalDate,
    val horizonDate: LocalDate,
    val age: Age,
    /** Days lived. 0 on the day of birth. */
    val elapsedDays: Long,
    /** Complete weeks lived: `elapsedDays / 7`. */
    val elapsedWeeks: Long,
    /** Complete calendar months lived. */
    val elapsedMonths: Long,
    /** Days between birth and the horizon. Always > 0 for a valid configuration. */
    val totalDays: Long,
    /** Days from today until the horizon. 0 once the horizon is reached or passed. */
    val remainingDays: Long,
    /** Complete weeks left until the horizon. */
    val remainingWeeks: Long,
    /** Share of the estimated span that has passed, 0.0..1.0. */
    val fraction: Double,
    /**
     * [fraction] in tenths of a percent, rounded *down*: 347 means 34.7 %.
     * Equals 1000 only when [remainingDays] is 0.
     */
    val percentTenths: Int,
    /**
     * True on the day the age in years increases. Follows [java.time.Period]: a person born on
     * 29 February turns a year older on 1 March in common years, consistent with [age].
     */
    val isBirthday: Boolean,
    /** Days lived past the horizon, 0 when the horizon is still ahead. */
    val daysBeyondHorizon: Long,
) {
    val isBeyondHorizon: Boolean get() = daysBeyondHorizon > 0 || remainingDays == 0L
}

/** The result of looking at a configuration on a given day. */
sealed interface LifeState {
    /** Onboarding has not been completed. */
    data object NotConfigured : LifeState

    /** A configuration exists but cannot be drawn, e.g. the device clock moved before the birth date. */
    data class Invalid(val problems: Set<ConfigProblem>) : LifeState

    /** A valid configuration. */
    data class Living(val config: LifeConfig, val snapshot: LifeSnapshot) : LifeState
}

/** Pure, deterministic life arithmetic. Inject [today]; never reads a clock itself. */
object LifeCalculator {

    fun state(config: LifeConfig?, today: LocalDate): LifeState {
        if (config == null) return LifeState.NotConfigured
        val problems = config.problems(today)
        if (problems.isNotEmpty()) return LifeState.Invalid(problems)
        return LifeState.Living(config, snapshot(config, today))
    }

    /**
     * Computes the snapshot. The configuration must be valid for [today]
     * (see [LifeConfig.problems]); invalid input throws [IllegalArgumentException].
     */
    fun snapshot(config: LifeConfig, today: LocalDate): LifeSnapshot {
        val problems = config.problems(today)
        require(problems.isEmpty()) { "Invalid configuration: $problems" }

        val birth = config.birthDate
        val horizon = config.horizonDate
        val period = Period.between(birth, today)
        val elapsedDays = ChronoUnit.DAYS.between(birth, today)
        val totalDays = ChronoUnit.DAYS.between(birth, horizon)
        val untilHorizon = ChronoUnit.DAYS.between(today, horizon)
        val remainingDays = untilHorizon.coerceAtLeast(0)

        val fraction = (elapsedDays.toDouble() / totalDays.toDouble()).coerceIn(0.0, 1.0)
        val percentTenths = when {
            remainingDays == 0L -> 1000
            // Integer maths avoids floating point surprises; capped at 999 while time remains.
            else -> ((elapsedDays * 1000) / totalDays).toInt().coerceIn(0, 999)
        }

        return LifeSnapshot(
            today = today,
            birthDate = birth,
            horizonDate = horizon,
            age = Age(period.years, period.months, period.days),
            elapsedDays = elapsedDays,
            elapsedWeeks = elapsedDays / 7,
            elapsedMonths = ChronoUnit.MONTHS.between(birth, today),
            totalDays = totalDays,
            remainingDays = remainingDays,
            remainingWeeks = remainingDays / 7,
            fraction = fraction,
            percentTenths = percentTenths,
            isBirthday = period.years > 0 && Period.between(birth, today.minusDays(1)).years < period.years,
            daysBeyondHorizon = (-untilHorizon).coerceAtLeast(0),
        )
    }
}
