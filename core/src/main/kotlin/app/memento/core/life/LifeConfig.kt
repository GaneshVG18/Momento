package app.memento.core.life

import java.time.LocalDate

/**
 * What the person tells MEMENTO about themselves. Nothing here is a prediction:
 * [lifespanYears] and [customTargetDate] are the person's own *estimate*, used only to
 * draw a horizon. MEMENTO never claims to know how long anyone will live.
 *
 * @property birthDate the person's date of birth, as a calendar date (no time, no zone).
 * @property lifespanYears the horizon in whole years, chosen by the person.
 * @property customTargetDate optional explicit horizon date. When set it replaces
 *   `birthDate + lifespanYears`.
 */
data class LifeConfig(
    val birthDate: LocalDate,
    val lifespanYears: Int,
    val customTargetDate: LocalDate? = null,
) {
    /** The horizon date: the person's custom date, or the birthday at [lifespanYears]. */
    val horizonDate: LocalDate
        get() = customTargetDate ?: birthDate.plusYears(lifespanYears.toLong())

    companion object {
        /** Bounds for the lifespan picker. Wide on purpose; the person decides. */
        const val MIN_LIFESPAN_YEARS = 1
        const val MAX_LIFESPAN_YEARS = 150

        /** Suggested starting value in onboarding. It is a suggestion, never a default truth. */
        const val SUGGESTED_LIFESPAN_YEARS = 80

        /** Oldest birth date accepted, relative to today. */
        const val MAX_AGE_YEARS = 150L
    }
}

/** Why a configuration cannot be used to draw a life. */
enum class ConfigProblem {
    /** The birth date is after today on this device's calendar. */
    BIRTH_DATE_IN_FUTURE,

    /** The birth date is more than [LifeConfig.MAX_AGE_YEARS] years ago. */
    BIRTH_DATE_TOO_OLD,

    /** Lifespan outside [LifeConfig.MIN_LIFESPAN_YEARS]..[LifeConfig.MAX_LIFESPAN_YEARS]. */
    LIFESPAN_OUT_OF_RANGE,

    /** The custom horizon is on or before the birth date. */
    HORIZON_NOT_AFTER_BIRTH,

    /** The custom horizon is more than [LifeConfig.MAX_LIFESPAN_YEARS] years after birth. */
    HORIZON_TOO_FAR,
}

/**
 * Checks a configuration against [today]. Returns every problem found, empty when valid.
 * Kept separate from the calculator so the onboarding form can show all problems at once.
 */
fun LifeConfig.problems(today: LocalDate): Set<ConfigProblem> = buildSet {
    if (birthDate.isAfter(today)) add(ConfigProblem.BIRTH_DATE_IN_FUTURE)
    if (birthDate.isBefore(today.minusYears(LifeConfig.MAX_AGE_YEARS))) add(ConfigProblem.BIRTH_DATE_TOO_OLD)
    if (customTargetDate == null &&
        lifespanYears !in LifeConfig.MIN_LIFESPAN_YEARS..LifeConfig.MAX_LIFESPAN_YEARS
    ) add(ConfigProblem.LIFESPAN_OUT_OF_RANGE)
    customTargetDate?.let { target ->
        if (!target.isAfter(birthDate)) add(ConfigProblem.HORIZON_NOT_AFTER_BIRTH)
        if (target.isAfter(birthDate.plusYears(LifeConfig.MAX_LIFESPAN_YEARS.toLong()))) {
            add(ConfigProblem.HORIZON_TOO_FAR)
        }
    }
}
