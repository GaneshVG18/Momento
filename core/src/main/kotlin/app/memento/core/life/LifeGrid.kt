package app.memento.core.life

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How the life grid is divided. */
enum class Granularity(
    /** Cells in one row; one row is always one year of age. */
    val columns: Int,
) {
    /** 52 cells per year of age. */
    WEEKS(52),

    /** 12 cells per year of age. */
    MONTHS(12),

    /** 1 cell per year of age, laid out 10 to a row by the renderer. */
    YEARS(1),
}

/**
 * The life drawn as cells. One *row* is one year of age, starting on the birthday, so each
 * row lines up with the person's own years rather than calendar years.
 *
 * Week cells: week `w` of age-year `y` covers the days
 * `[birthday(y) + 7w, birthday(y) + 7w + 7)`. A year of age has 365 or 366 days, which is
 * 52 weeks plus one or two days; those extra days stay in the 52nd cell. That keeps every
 * row exactly 52 cells wide. Because of this the grid's count can differ by a few cells from
 * [LifeSnapshot.elapsedWeeks], which is the exact `days / 7`. The UI labels the grid as
 * "years of weeks", not as an exact week counter.
 */
data class LifeGrid(
    val granularity: Granularity,
    /** All cells up to the horizon. The last row may be partial when the horizon is not a birthday. */
    val totalCells: Int,
    /** Cells fully in the past. Equals the index of the current cell. */
    val completedCells: Int,
    /** Index of the cell that contains today, or -1 when today is at or past the horizon. */
    val currentIndex: Int,
    /** Rows (years of age) needed to show every cell. */
    val rows: Int,
) {
    val columns: Int get() = granularity.columns

    fun stateOf(index: Int): CellState = when {
        index < completedCells -> CellState.PAST
        index == currentIndex -> CellState.CURRENT
        index < totalCells -> CellState.FUTURE
        else -> CellState.OUTSIDE
    }

    companion object {
        fun of(snapshot: LifeSnapshot, granularity: Granularity): LifeGrid {
            val birth = snapshot.birthDate
            val total = cellIndex(birth, snapshot.horizonDate, granularity)
                .coerceAtLeast(1)
            val todayIndex = cellIndex(birth, snapshot.today, granularity)
            val atOrBeyond = snapshot.remainingDays == 0L
            val current = if (atOrBeyond) -1 else todayIndex.coerceAtMost(total - 1)
            val completed = if (atOrBeyond) total else current
            val rows = (total + granularity.columns - 1) / granularity.columns
            return LifeGrid(granularity, total, completed, current, rows)
        }

        /** The index of the cell containing [date], counting from the birth cell at 0. */
        fun cellIndex(birth: LocalDate, date: LocalDate, granularity: Granularity): Int {
            val years = ChronoUnit.YEARS.between(birth, date).toInt()
            return when (granularity) {
                Granularity.YEARS -> years
                Granularity.MONTHS -> ChronoUnit.MONTHS.between(birth, date).toInt()
                Granularity.WEEKS -> {
                    val yearStart = birth.plusYears(years.toLong())
                    val week = (ChronoUnit.DAYS.between(yearStart, date) / 7).toInt().coerceAtMost(51)
                    years * 52 + week
                }
            }
        }
    }
}

enum class CellState { PAST, CURRENT, FUTURE, OUTSIDE }
